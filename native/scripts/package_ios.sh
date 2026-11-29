#!/usr/bin/env bash
# Packages the iOS build into two xcframeworks:
#   WebRTCiOS.xcframework         dynamic, for Swift Package Manager
#   WebRTCiOSStatic.xcframework  static library + headers, bundled by the KMP klib
#
# The static library is prelinked (ld -r) from exactly the inputs the dynamic framework
# was linked from, which include Chromium's libc++ and the Rust std, using an exported-symbols list:
# only the MSRTC ObjC classes and the public C API stay visible; every C++,
# BoringSSL, abseil and FFmpeg symbol becomes private so it cannot clash with
# another WebRTC linked into the same app. Public C functions/constants are
# re-exported with an MS prefix (kRTCFoo -> MSkRTCFoo) and the headers follow.
#
# Usage: package_ios.sh <path to webrtc/src> <output dir>
set -euo pipefail

SRC="$(cd "${1:?usage: package_ios.sh <webrtc/src> <out>}" && pwd)"
OUT="${2:?usage: package_ios.sh <webrtc/src> <out>}"
NAME="WebRTCiOS"
MIN_IOS="15.0"
DEF="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)/webrtc-kmp/src/nativeInterop/cinterop/$NAME.def"
SLICES=("device:ios:ios-arm64:iphoneos" "simulator:ios-simulator:ios-arm64-simulator:iphonesimulator")

die() { printf "ERROR: %b\n" "$*" >&2; exit 1; }

# Rewrites source-tree and WebRTC/ imports in public headers to <WebRTCiOS/...>.
fix_imports() {
  find "$1" -name "*.h" -print0 | xargs -0 perl -pi -e \
    "s#\"sdk/objc/[^\"]*/(\\w+\\.h)\"#<$NAME/\$1>#g; s#<WebRTC/#<$NAME/#g"
  if grep -rqE '#(import|include) "sdk/' "$1"; then die "source-tree imports remain in $1"; fi
}

[ -f "$DEF" ] || die "$DEF not found"
LINKER_OPTS="$(sed -n '/^linkerOpts/,/[^\\]$/p' "$DEF" | tr -d '\\\n' | sed 's/^linkerOpts *= *//')"
[ -n "$LINKER_OPTS" ] || die "linkerOpts not found in $DEF"

# Prints the object files, archives and rlibs the dynamic framework binary was linked from,
# read from the GN-generated .ninja files of a build directory.
link_inputs() {
  python3 - "$1" "$NAME" <<'PY_EOF'
import glob, os, re, sys

build_dir, name = sys.argv[1], sys.argv[2]
TOKEN = re.compile(r"(?:\$.|[^\s$])+")


def split(text):
    return [re.sub(r"\$(.)", r"\1", t) for t in TOKEN.findall(text)]


matches = []
for path in glob.glob(os.path.join(build_dir, "**", "*.ninja"), recursive=True):
    lines = open(path, encoding="utf-8", errors="surrogateescape").read().replace("$\n", "").split("\n")
    for i, line in enumerate(lines):
        if not line.startswith("build ") or "solink" not in line:
            continue
        head, _, tail = re.split(r"(?<!\$)(:) ", line[6:], maxsplit=1)
        rule, *inputs = split(tail)
        if not rule.endswith("solink") or name not in [os.path.basename(o) for o in split(head)]:
            continue
        variables = {}
        for var in lines[i + 1:]:
            if not var.startswith("  "):
                break
            key, _, value = var.strip().partition(" = ")
            variables[key] = split(value)
        matches.append((path, line, inputs, variables))

if len(matches) != 1:
    sys.exit(f"ERROR: expected one solink of {name} in {build_dir}, found {len(matches)}: {[m[0] for m in matches]}")
path, line, inputs, variables = matches[0]
explicit = inputs[:inputs.index("||")] if "||" in inputs else inputs
files = [t for t in explicit if t != "|"] + variables.get("rlibs", [])
files = [f for f in files if not os.path.basename(f).startswith("libclang_rt")]
for flag in variables.get("ldflags", []):
    if flag in ("-ObjC", "-Wl,-ObjC"):
        print("-ObjC")
    elif flag.startswith("-Wl,-force_load,"):
        files.append(flag.split(",", 2)[2])
seen = set()
counts = {".o": 0, ".a": 0, ".rlib": 0}
for f in files:
    ext = os.path.splitext(f)[1]
    if ext in counts and f not in seen:
        seen.add(f)
        counts[ext] += 1
        print(os.path.normpath(os.path.join(build_dir, f)))
summary = ", ".join(f"{n} {ext}" for ext, n in counts.items())
print(f"{os.path.relpath(path, build_dir)}: {summary}", file=sys.stderr)
if counts[".o"] + counts[".a"] == 0:
    sys.exit(f"ERROR: no object files or archives in the {name} link:\n{line[:2000]}")
PY_EOF
}

mkdir -p "$OUT"
OUT="$(cd "$OUT" && pwd)"
WORK="$OUT/work"
rm -rf "$WORK" "$OUT/$NAME.xcframework" "$OUT/${NAME}Static.xcframework"
mkdir -p "$WORK"

echo ">>> Packaging dynamic $NAME.xcframework"
dyn_args=()
for slice in "${SLICES[@]}"; do
  IFS=: read -r env _ _ _ <<<"$slice"
  fw="$SRC/out/$env/$NAME.framework"
  [ -d "$fw" ] || die "$fw not found; did build_ios_libs.py run with rename_ios.sh?"
  otool -D "$fw/$NAME" | grep -q "@rpath/$NAME.framework/$NAME" || die "unexpected install name in $fw"
  fix_imports "$fw/Headers"
  dyn_args+=(-framework "$fw")
done
xcodebuild -create-xcframework "${dyn_args[@]}" -output "$OUT/$NAME.xcframework"
[ -f "$SRC/out/WebRTC.xcframework/LICENSE.md" ] && cp "$SRC/out/WebRTC.xcframework/LICENSE.md" "$OUT/$NAME.xcframework/"

static_args=()
for slice in "${SLICES[@]}"; do
  IFS=: read -r env platform slice_id sdk <<<"$slice"
  libs_dir="$SRC/out/${env}_arm64_libs"
  dylib="$SRC/out/$env/$NAME.framework/$NAME"
  dir="$WORK/$slice_id"
  mkdir -p "$dir/Headers/$NAME"

  echo ">>> [$slice_id] Collecting the framework link inputs"
  link_inputs "$libs_dir" > "$dir/inputs.txt"

  echo ">>> [$slice_id] Computing exported symbols"
  nm -gUj "$dylib" | sort -u > "$dir/public.txt"
  : > "$dir/exported.txt"
  : > "$dir/renamed.txt"
  alias_args=()
  while IFS= read -r sym; do
    case "$sym" in
      _OBJC_*) echo "$sym" >> "$dir/exported.txt" ;;
      __Z*|___*) ;;
      _*)
        echo "_MS${sym#_}" >> "$dir/exported.txt"
        echo "${sym#_}" >> "$dir/renamed.txt"
        alias_args+=(-alias "$sym" "_MS${sym#_}")
        ;;
    esac
  done < "$dir/public.txt"
  [ -s "$dir/exported.txt" ] || die "no exported symbols found in $dylib"

  echo ">>> [$slice_id] Prelinking"
  grep -vx -- -ObjC "$dir/inputs.txt" > "$dir/files.txt"
  xcrun -sdk "$sdk" ld -r -arch arm64 \
    -platform_version "$platform" "$MIN_IOS" "$MIN_IOS" \
    -filelist "$dir/files.txt" $(grep -x -- -ObjC "$dir/inputs.txt" | head -1) \
    -exported_symbols_list "$dir/exported.txt" \
    "${alias_args[@]}" \
    -o "$dir/$NAME.o"
  xcrun -sdk "$sdk" libtool -static -o "$dir/lib$NAME.a" "$dir/$NAME.o"
  xcrun -sdk "$sdk" strip -S "$dir/lib$NAME.a"
  rm "$dir/$NAME.o"

  echo ">>> [$slice_id] Verifying symbol visibility"
  missing="$(comm -23 <(sort -u "$dir/exported.txt") <(nm -gUj "$dir/lib$NAME.a" 2>/dev/null | grep -v ':$' | sort -u))"
  [ -z "$missing" ] || die "public symbols missing from the static library:\n$(echo "$missing" | head -20)"
  leaked="$(nm -gUj "$dir/lib$NAME.a" 2>/dev/null | grep -vE '^(_OBJC_|_MS|$)' | grep -v ':$' || true)"
  [ -z "$leaked" ] || die "non-prefixed global symbols leaked from the static library:\n$(echo "$leaked" | head -20)"

  echo ">>> [$slice_id] Preparing headers"
  cp -R "$SRC/out/$env/$NAME.framework/Headers/." "$dir/Headers/$NAME/"
  [ -f "$dir/Headers/$NAME/WebRTC.h" ] && mv "$dir/Headers/$NAME/WebRTC.h" "$dir/Headers/$NAME/$NAME.h"
  [ -f "$dir/Headers/$NAME/$NAME.h" ] || die "umbrella header $NAME.h missing"
  fix_imports "$dir/Headers"
  if [ -s "$dir/renamed.txt" ]; then
    pattern="$(paste -sd'|' "$dir/renamed.txt")"
    find "$dir/Headers" -name "*.h" -print0 | xargs -0 perl -pi -e "s/\\b($pattern)\\b/MS\$1/g"
  fi

  echo ">>> [$slice_id] Link check with the cinterop linkerOpts"
  # shellcheck disable=SC2086
  xcrun -sdk "$sdk" clang -arch arm64 -target "arm64-apple-$( [ "$env" = simulator ] && echo "ios$MIN_IOS-simulator" || echo "ios$MIN_IOS" )" \
    -dynamiclib -o "$WORK/linkcheck-$slice_id.dylib" \
    -Wl,-force_load,"$dir/lib$NAME.a" $LINKER_OPTS \
    || die "static library does not link with the linkerOpts in $DEF; the dynamic framework links:\n$(otool -L "$dylib")"

  static_args+=(-library "$dir/lib$NAME.a" -headers "$dir/Headers")
done

echo ">>> Packaging static ${NAME}Static.xcframework"
xcodebuild -create-xcframework "${static_args[@]}" -output "$OUT/${NAME}Static.xcframework"
[ -f "$OUT/$NAME.xcframework/LICENSE.md" ] && cp "$OUT/$NAME.xcframework/LICENSE.md" "$OUT/${NAME}Static.xcframework/"

rm -rf "$WORK"
echo ">>> iOS packaging complete: $OUT"
