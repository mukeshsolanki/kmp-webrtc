#!/usr/bin/env bash
# Installs the kmp-webrtc customizations into a shiguredo-webrtc-build/webrtc-build
# checkout: H.265 (upstream patches), AAC via FFmpeg, GOP=30, the
# com.mukeshsolanki.webrtc / MSRTC renames, three Android ABIs (arm64, armv7, x86_64) and
# Java 17 bytecode in the Android classes.jar.
#
# Usage: native/setup.sh <path to webrtc-build checkout>
# Idempotent and fail-loud: every run.py edit is anchor-checked and ast-verified.
set -euo pipefail

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
UP="$(cd "${1:?usage: setup.sh <webrtc-build checkout>}" && pwd)"

for f in run.py patches; do
  [ -e "$UP/$f" ] || { echo "ERROR: $UP/$f not found; not a webrtc-build checkout." >&2; exit 1; }
done

cp "$HERE"/patches/*.patch "$UP/patches/"
mkdir -p "$UP/scripts/kmp"
cp "$HERE"/scripts/*.sh "$UP/scripts/kmp/"
chmod +x "$UP"/scripts/kmp/*.sh
[ -f "$UP/run.py.orig" ] || cp "$UP/run.py" "$UP/run.py.orig"

python3 - "$UP/run.py" <<'PY'
import ast
import sys

path = sys.argv[1]
src = open(path).read()
orig = src


def fail(msg):
    sys.exit(f"ERROR: {msg}. run.py left unchanged.")


def add_patches(src, target):
    key = f'    "{target}": ['
    if key not in src:
        fail(f"PATCHES list for {target} not found")
    start = src.index(key)
    close = src.index("    ],", start)
    block = src[start:close]
    for patch in ("aac.patch", "gop.patch"):
        if f'"{patch}"' not in block:
            src = src[:close] + f'        "{patch}",\n' + src[close:]
            close = src.index("    ],", start)
            block = src[start:close]
    return src


def inject_before(src, func, needle, code, marker):
    if marker in src:
        return src
    fstart = src.index(f"def {func}(")
    fend = src.index("\ndef ", fstart + 1)
    npos = src.find(needle, fstart, fend)
    if npos < 0:
        fail(f"{needle!r} not found in {func}")
    line_start = src.rindex("\n", 0, npos) + 1
    return src[:line_start] + code + src[line_start:]


for target in ("android_sdk", "ios_sdk"):
    src = add_patches(src, target)

old_archs = 'ANDROID_SDK_ARCHS = ["arm64-v8a"]'
new_archs = 'ANDROID_SDK_ARCHS = ["arm64-v8a", "armeabi-v7a", "x86_64"]'
if new_archs not in src:
    if old_archs not in src:
        fail("ANDROID_SDK_ARCHS anchor not found")
    src = src.replace(old_archs, new_archs, 1)

android_marker = "# kmp-webrtc: android customizations"
src = inject_before(
    src,
    "build_webrtc_android_sdk",
    "    with cd(webrtc_src_dir):",
    f"    {android_marker}\n"
    '    for script in ("enable_ffmpeg_aac.sh", "rename_android.sh", "java17_android.sh"):\n'
    '        cmd(["bash", os.path.join(BASE_DIR, "scripts", "kmp", script), webrtc_src_dir])\n',
    android_marker,
)
src = src.replace(
    '("enable_ffmpeg_aac.sh", "rename_android.sh"):',
    '("enable_ffmpeg_aac.sh", "rename_android.sh", "java17_android.sh"):',
)

ios_marker = "# kmp-webrtc: ios customizations"
src = inject_before(
    src,
    "build_webrtc_ios_sdk",
    "    cmd(",
    f"    {ios_marker}\n"
    '    for script in ("enable_ffmpeg_aac.sh", "rename_ios.sh"):\n'
    '        cmd(["bash", os.path.join(BASE_DIR, "scripts", "kmp", script), webrtc_src_dir])\n',
    ios_marker,
)

deploy = '"--deployment-target",\n            "15.0",\n'
fstart = src.index("def build_webrtc_ios_sdk(")
fend = src.index("\ndef ", fstart + 1)
if deploy not in src[fstart:fend]:
    anchor = '            "--build_config",\n'
    apos = src.find(anchor, fstart, fend)
    if apos < 0:
        fail("--build_config anchor not found in build_webrtc_ios_sdk")
    src = src[:apos] + "            " + deploy + src[apos:]

license_old = '        ts += ["--target", t]'
license_new = '        ts += ["--target", t.replace("libjingle_peerconnection_so", "libjingle_peerconnection_s1")]'
if license_new not in src:
    if license_old not in src:
        fail("generate_licenses --target anchor not found")
    src = src.replace(license_old, license_new, 1)

if src != orig:
    try:
        ast.parse(src)
    except SyntaxError as e:
        fail(f"edited run.py does not parse ({e})")
    open(path, "w").write(src)
    print(">>> run.py edited")
else:
    print(">>> run.py already up to date")
PY

echo ">>> setup.sh done"
