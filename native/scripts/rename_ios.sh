#!/usr/bin/env bash
# Source-level iOS rename, run after patches and before build_ios_libs.py:
#   ObjC types    RTCFoo         -> MSRTCFoo (via the upstream RTC_OBJC_TYPE_PREFIX hook;
#                 bare references added by upstream patches are wrapped in RTC_OBJC_TYPE)
#   Framework     WebRTC.framework -> WebRTCiOS.framework
#
# Usage: rename_ios.sh <path to webrtc/src>
set -euo pipefail

SRC="${1:?usage: rename_ios.sh <webrtc/src>}"
NAME="WebRTCiOS"
MACROS="$SRC/sdk/objc/base/RTCMacros.h"
SDK_GN="$SRC/sdk/BUILD.gn"
LIBS_PY="$SRC/tools_webrtc/ios/build_ios_libs.py"

die() { echo "ERROR: $*" >&2; exit 1; }

echo ">>> Setting RTC_OBJC_TYPE_PREFIX to MS"
perl -0pi -e 's/#ifndef RTC_OBJC_TYPE_PREFIX\n#define RTC_OBJC_TYPE_PREFIX\n#endif/#ifndef RTC_OBJC_TYPE_PREFIX\n#define RTC_OBJC_TYPE_PREFIX MS\n#endif/' "$MACROS"
grep -q "^#define RTC_OBJC_TYPE_PREFIX MS$" "$MACROS" || die "could not set the ObjC prefix in $MACROS"

echo ">>> Wrapping bare references to prefixed ObjC types in RTC_OBJC_TYPE()"
# Upstream patches sometimes name prefixed types directly, which only compiles without a prefix.
python3 - "$SRC" <<'PY'
import os, re, sys

MACRO = re.compile(r"RTC_OBJC_TYPE\s*\(\s*(\w+)\s*\)")
STRING_OR_COMMENT = re.compile(r'"(?:\\.|[^"\\\n])*"|//[^\n]*|/\*.*?\*/', re.S)


def objc_files(src):
    for root in ("sdk", "modules"):
        for d, _, fs in os.walk(os.path.join(src, root)):
            for f in fs:
                if f.endswith((".h", ".m", ".mm")):
                    yield os.path.join(d, f)


def wrap(text, bare):
    protected = []

    def keep(m):
        protected.append(m.group(0))
        return f"\0{len(protected) - 1}\0"

    masked = MACRO.sub(keep, text)
    masked = STRING_OR_COMMENT.sub(keep, masked)
    masked = re.sub(r"#\s*(?:import|include|pragma)[^\n]*", keep, masked)
    masked, n = bare.subn(r"RTC_OBJC_TYPE(\1)", masked)
    while "\0" in masked:
        masked = re.sub(r"\0(\d+)\0", lambda m: protected[int(m.group(1))], masked)
    return masked, n


def main(src, dry_run):
    files = list(objc_files(src))
    names = set()
    for f in files:
        names |= set(MACRO.findall(open(f, encoding="utf-8", errors="surrogateescape").read()))
    bare = re.compile(r"(?<![\w:.])(%s)\b" % "|".join(sorted(names, key=len, reverse=True)))
    total = 0
    for f in files:
        if f.endswith("RTCMacros.h"):
            continue
        text = open(f, encoding="utf-8", errors="surrogateescape").read()
        new, n = wrap(text, bare)
        if n:
            total += n
            print(f"{n:3d} {os.path.relpath(f, src)}")
            if not dry_run:
                open(f, "w", encoding="utf-8", errors="surrogateescape").write(new)
    print(f"wrapped {total} bare references to {len(names)} prefixed types")


main(sys.argv[1], False)
PY

echo ">>> Renaming the framework to $NAME"
perl -pi -e "s/output_name = \"WebRTC\"/output_name = \"$NAME\"/g; s/\\\$root_build_dir\\/WebRTC\\.framework/\\\$root_build_dir\\/$NAME.framework/g" "$SDK_GN"
perl -pi -e "s/^SDK_FRAMEWORK_NAME = 'WebRTC\\.framework'/SDK_FRAMEWORK_NAME = '$NAME.framework'/; s/^SDK_DSYM_NAME = 'WebRTC\\.dSYM'/SDK_DSYM_NAME = '$NAME.dSYM'/; s/\\(SDK_FRAMEWORK_NAME, 'WebRTC'\\)/(SDK_FRAMEWORK_NAME, '$NAME')/; s/'DWARF', 'WebRTC'\\)/'DWARF', '$NAME')/" "$LIBS_PY"
grep -q "output_name = \"$NAME\"" "$SDK_GN" || die "framework output_name not renamed in $SDK_GN"
grep -q "SDK_FRAMEWORK_NAME = '$NAME.framework'" "$LIBS_PY" || die "SDK_FRAMEWORK_NAME not renamed in $LIBS_PY"
if grep -qE "'WebRTC'\)" "$LIBS_PY"; then die "WebRTC binary name remains in $LIBS_PY"; fi
PLIST="$SRC/sdk/objc/Info.plist"
perl -pi -e "s#<string>WebRTC</string>#<string>$NAME</string>#g; s#<string>org\\.webrtc\\.WebRTC</string>#<string>com.mukeshsolanki.webrtc.$NAME</string>#" "$PLIST"
if grep -qE "<string>(WebRTC|org\.webrtc\.WebRTC)</string>" "$PLIST"; then die "WebRTC name remains in $PLIST"; fi

echo ">>> iOS rename complete"
