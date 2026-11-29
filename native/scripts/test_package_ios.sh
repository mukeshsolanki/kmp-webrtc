#!/usr/bin/env bash
# End-to-end check of package_ios.sh on a tiny fake WebRTC build (seconds instead of a full build).
# The fake has an ObjC class, a public C function and constant, an internal C++ helper in an
# archive, an rlib and a clang runtime archive that duplicates a compiler-runtime symbol of the rlib, linked like the real framework. It then links an app against the static
# xcframework next to a library that defines the same internal symbol and runs it in a simulator.
#
# Usage: test_package_ios.sh   (macOS with Xcode)
set -euo pipefail

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
T="$(mktemp -d)"
trap 'rm -rf "$T"' EXIT
NAME="WebRTCiOS"
INSTALL_NAME="@rpath/$NAME.framework/$NAME"

die() { echo "ERROR: $*" >&2; exit 1; }

mkdir -p "$T/fake/sdk/objc/base" "$T/src/out"
cd "$T/fake"
printf '#define RTC_OBJC_TYPE_PREFIX MS\n' > sdk/objc/base/RTCMacros.h
cat > RTCFoo.h <<'EOF'
#import <Foundation/Foundation.h>
#import "sdk/objc/base/RTCMacros.h"
extern NSString * const kRTCFooKey;
#ifdef __cplusplus
extern "C"
#endif
void RTCSetMinDebugLogLevel(int level);
@interface MSRTCFoo : NSObject
- (int)value;
@end
EOF
cat > foo.mm <<'EOF'
#import "RTCFoo.h"
#include <string>
int internal_helper(const std::string& s);
extern "C" int rust_fn(void);
extern "C" int __os_check(void);
NSString * const kRTCFooKey = @"foo";
void RTCSetMinDebugLogLevel(int level) { (void)level; }
@implementation MSRTCFoo
- (int)value { return internal_helper("abc") + rust_fn() + __os_check(); }
@end
EOF
printf '#include <string>\nint internal_helper(const std::string& s) { return (int)s.size(); }\n' > helper.cc
printf 'int rust_fn(void) { return 3; }\nint __os_check(void) { return 1; }\n' > rust.c
printf 'int __os_check(void) { return 1; }\n' > clang_rt.c
echo '__attribute__((used)) static const char rust_metadata[] = "meta";' > rmeta.c

for env in device simulator; do
  if [ "$env" = device ]; then sdk=iphoneos; target=arm64-apple-ios15.0; platform=iPhoneOS
  else sdk=iphonesimulator; target=arm64-apple-ios15.0-simulator; platform=iPhoneSimulator; fi
  libs="$T/src/out/${env}_arm64_libs"
  fw="$T/src/out/$env/$NAME.framework"
  mkdir -p "$libs/obj/sdk/base dir" "$libs/obj/api" "$libs/obj/build/rust/std" "$fw/Headers" "$fw/Modules"
  xcrun -sdk "$sdk" clang++ -target "$target" -fobjc-arc -I. -c foo.mm -o "$libs/obj/sdk/base dir/foo.o"
  xcrun -sdk "$sdk" clang++ -target "$target" -c helper.cc -o helper.o
  xcrun -sdk "$sdk" libtool -static -o "$libs/obj/api/libhelper.a" helper.o
  xcrun -sdk "$sdk" clang -target "$target" -c rust.c -o rust.o
  xcrun -sdk "$sdk" clang -target "$target" -c rmeta.c -o lib.rmeta
  xcrun ar rcs "$libs/obj/build/rust/std/libstd.rlib" rust.o lib.rmeta
  mkdir -p "$T/src/third_party/llvm-build/$env"
  xcrun -sdk "$sdk" clang -target "$target" -c clang_rt.c -o clang_rt.o
  xcrun -sdk "$sdk" libtool -static -o "$T/src/third_party/llvm-build/$env/libclang_rt.ios.a" clang_rt.o
  cat > "$libs/obj/sdk/framework_objc_shared_library.ninja" <<EOF
build obj/sdk/framework_objc_shared_library/$NAME obj/sdk/framework_objc_shared_library/$NAME.TOC: solink obj/sdk/base\$ dir/foo.o obj/api/libhelper.a ../../third_party/llvm-build/$env/libclang_rt.ios.a | ../../build/toolchain/apple/linker_driver.py obj/build/rust/std/libstd.rlib || obj/sdk/framework_objc.stamp
  ldflags = -Wl,-ObjC -Wl,-install_name,$INSTALL_NAME
  rlibs = obj/build/rust/std/libstd.rlib
build obj/other/libother.dylib: solink obj/sdk/base\$ dir/foo.o
EOF
  (cd "$libs" && xcrun -sdk "$sdk" clang++ -target "$target" -dynamiclib -framework Foundation \
    -install_name "$INSTALL_NAME" "obj/sdk/base dir/foo.o" obj/api/libhelper.a obj/build/rust/std/libstd.rlib \
    "../../third_party/llvm-build/$env/libclang_rt.ios.a" \
    -o "$fw/$NAME")
  cp RTCFoo.h sdk/objc/base/RTCMacros.h "$fw/Headers/"
  printf '#import <WebRTC/RTCFoo.h>\n' > "$fw/Headers/$NAME.h"
  printf 'framework module %s {\n  umbrella header "%s.h"\n  export *\n}\n' "$NAME" "$NAME" > "$fw/Modules/module.modulemap"
  /usr/libexec/PlistBuddy -c "Add :CFBundleExecutable string $NAME" -c "Add :CFBundleIdentifier string com.mukeshsolanki.webrtc.$NAME" \
    -c "Add :CFBundlePackageType string FMWK" -c "Add :CFBundleShortVersionString string 1.0" -c "Add :CFBundleVersion string 1" \
    -c "Add :MinimumOSVersion string 15.0" -c "Add :CFBundleSupportedPlatforms array" \
    -c "Add :CFBundleSupportedPlatforms:0 string $platform" "$fw/Info.plist" > /dev/null
done

echo ">>> Running package_ios.sh on the fake build"
"$HERE/package_ios.sh" "$T/src" "$T/dist"

echo ">>> Linking and running an app against the static xcframework"
slice="$T/dist/${NAME}Static.xcframework/ios-arm64-simulator"
cat > "$T/app.m" <<'EOF'
#import <WebRTCiOS/WebRTCiOS.h>
int rust_fn(void);
int main(void) {
  MSRTCSetMinDebugLogLevel(1);
  int ours = [[MSRTCFoo new] value];
  printf("ours=%d key=%s other=%d\n", ours, MSkRTCFooKey.UTF8String, rust_fn());
  return ours == 7 && rust_fn() == 99 ? 0 : 1;
}
EOF
printf 'int rust_fn(void) { return 99; }\n' > "$T/other.c"
xcrun -sdk iphonesimulator clang -target arm64-apple-ios15.0-simulator -fobjc-arc -I"$slice/Headers" \
  "$T/app.m" "$T/other.c" "$slice/lib$NAME.a" -framework Foundation -lc++ -o "$T/app"
device="$(xcrun simctl list devices booted | sed -nE 's/.*\(([0-9A-F-]{36})\) \(Booted\).*/\1/p' | head -1)"
if [ -z "$device" ]; then
  device="$(xcrun simctl list devices available | sed -nE 's/.*iPhone.*\(([0-9A-F-]{36})\).*/\1/p' | head -1)"
  [ -n "$device" ] || die "no iPhone simulator available"
  xcrun simctl boot "$device"
  trap 'xcrun simctl shutdown "$device" >/dev/null 2>&1 || true; rm -rf "$T"' EXIT
fi
xcrun simctl spawn "$device" "$T/app" || die "the app linked against the static library did not run correctly"
echo ">>> package_ios.sh test passed"
