#!/usr/bin/env bash
# Makes Chromium's javac emit Java 17 bytecode for the Android SDK.
# Chromium compiles with `--release 25` and relies on D8 to desugar inside an APK, but an AAR's
# classes.jar is never desugared, so Java 25 class files would break JDK 17/21 host tests and
# older toolchains of every consumer. Java 17 is the floor AGP 8+ already requires.
#
# Usage: java17_android.sh <path to webrtc/src>
set -euo pipefail

SRC="${1:?usage: java17_android.sh <webrtc/src>}"

python3 - "$SRC/build/android/gyp/compile_java.py" <<'PY'
import re
import sys

path = sys.argv[1]
src = open(path).read()
pattern = re.compile(r"('--release',\s*(?:#[^\n]*\n\s*)*)'(\d+)'")
matches = pattern.findall(src)
if len(matches) != 1:
    sys.exit(f"ERROR: expected one --release value in {path}, found {len(matches)}")
if matches[0][1] == "17":
    print(">>> compile_java.py already targets Java 17")
else:
    open(path, "w").write(pattern.sub(r"\g<1>'17'", src))
    print(f">>> compile_java.py --release {matches[0][1]} -> 17")
PY
