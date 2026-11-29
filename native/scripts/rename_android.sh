#!/usr/bin/env bash
# Renames the Android SDK so it can live next to any other libwebrtc in one APK:
#   Java package  org.webrtc                 -> com.mukeshsolanki.webrtc
#   JNI symbols   Java_org_webrtc_*          -> Java_com_mukeshsolanki_webrtc_*
#   Native lib    libjingle_peerconnection_so -> libjingle_peerconnection_s1
#
# Usage: rename_android.sh <path to webrtc/src>
set -euo pipefail

SRC="${1:?usage: rename_android.sh <webrtc/src>}"
cd "$SRC"

die() { echo "ERROR: $*" >&2; exit 1; }

echo ">>> Moving */org/webrtc to */com/mukeshsolanki/webrtc"
while IFS= read -r -d '' dir; do
  base="${dir%/org/webrtc}"
  mkdir -p "$base/com/mukeshsolanki"
  mv "$dir" "$base/com/mukeshsolanki/webrtc"
  rmdir "$base/org" 2>/dev/null || true
done < <(find . -type d -path "*/org/webrtc" -not -path "*/.git/*" -print0)

echo ">>> Rewriting org.webrtc / org/webrtc / org_webrtc references"
grep -rlIE --exclude-dir=.git "org[./_]webrtc" . | while IFS= read -r f; do
  perl -pi -e 's!org([./_])webrtc!com${1}mukeshsolanki${1}webrtc!g' "$f"
done

echo ">>> Renaming jingle_peerconnection_so to jingle_peerconnection_s1"
grep -rlI --exclude-dir=.git "jingle_peerconnection_so" . | while IFS= read -r f; do
  perl -pi -e 's/jingle_peerconnection_so/jingle_peerconnection_s1/g' "$f"
done

[ -d sdk/android/api/com/mukeshsolanki/webrtc ] || die "sdk/android/api was not moved"
if grep -rqE --include=*.java --include=*.kt --include=*.gn --include=*.cc --include=*.h "org[./_]webrtc" sdk/android; then
  die "org.webrtc references remain under sdk/android"
fi

echo ">>> Android rename complete"
