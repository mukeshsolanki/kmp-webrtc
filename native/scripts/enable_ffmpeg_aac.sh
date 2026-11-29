#!/usr/bin/env bash
# Enables the FFmpeg AAC decoder/encoder in Chromium-branded FFmpeg for every
# Android ABI we ship (arm64, arm-neon, x64) and iOS arm64 (device + simulator).
#
# Upstream only compiles AAC for ffmpeg_branding == "Chrome"; WebRTC builds
# "Chromium". Everything here is position independent (no line-anchored diffs)
# and fails loudly, because a silent miss ships a binary whose AAC negotiates
# in SDP but decodes to silence.
#
# Usage: enable_ffmpeg_aac.sh <path to webrtc/src>
set -euo pipefail

SRC="${1:?usage: enable_ffmpeg_aac.sh <webrtc/src>}"
FF="$SRC/third_party/ffmpeg"
CFG="$FF/chromium/config/Chromium"
GNI="$FF/ffmpeg_generated.gni"
MARKER="kmp-webrtc:aac"
CONFIG_DIRS=(android/arm64 android/arm-neon android/x64 ios/arm64)

die() { echo "ERROR: $*" >&2; exit 1; }

[ -f "$GNI" ] || die "$GNI not found; is FFmpeg checked out?"

echo ">>> Flipping AAC config switches"
for dir in "${CONFIG_DIRS[@]}"; do
  cc="$CFG/$dir/config_components.h"
  ch="$CFG/$dir/config.h"
  [ -f "$cc" ] && [ -f "$ch" ] || die "FFmpeg config $dir missing; layout changed"
  perl -pi -e 's/^#define (CONFIG_AAC_DECODER|CONFIG_AAC_LATM_DECODER|CONFIG_AAC_PARSER|CONFIG_AAC_LATM_PARSER|CONFIG_AAC_ENCODER|CONFIG_AAC_ADTSTOASC_BSF) 0$/#define $1 1/' "$cc"
  perl -pi -e 's/^#define (CONFIG_ADTS_HEADER|CONFIG_AUDIO_FRAME_QUEUE|CONFIG_SINEWIN) 0$/#define $1 1/' "$ch"
  grep -q "^#define CONFIG_AAC_DECODER 1$" "$cc" || die "CONFIG_AAC_DECODER not enabled in $cc"
  grep -q "^#define CONFIG_AAC_ENCODER 1$" "$cc" || die "CONFIG_AAC_ENCODER not enabled in $cc"
done

echo ">>> Registering AAC in codec_list.c"
for dir in "${CONFIG_DIRS[@]}"; do
  cl="$CFG/$dir/libavcodec/codec_list.c"
  [ -f "$cl" ] || die "$cl not found"
  if ! grep -q "ff_aac_decoder" "$cl"; then
    perl -0pi -e 's/(\n)([ \t]*)(NULL };)/$1$2&ff_aac_decoder,\n$2&ff_aac_encoder,\n$2$3/' "$cl"
  fi
  for sym in ff_aac_decoder ff_aac_encoder; do
    grep -q "&$sym," "$cl" || die "failed to register $sym in $cl"
  done
done

echo ">>> Synthesizing autorename shims"
# shim <dir relative to ffmpeg> <shim name> <include line>
shim() {
  local path="$FF/$1/$2"
  [ -f "$path" ] || printf '%s\n' "$3" > "$path"
  [ -f "$path" ] || die "could not create $path"
}
shim libavcodec/aarch64 autorename_libavcodec_aarch64_aacencdsp_neon.S \
  '#include "../../third_party/ffmpeg/libavcodec/aarch64/aacencdsp_neon.S"'
shim libavcodec/x86 autorename_libavcodec_x86_lpc.asm \
  '%include "../../third_party/ffmpeg/libavcodec/x86/lpc.asm"'

echo ">>> Adding AAC sources to ffmpeg_generated.gni"
if ! grep -q "$MARKER" "$GNI"; then
  cat >> "$GNI" <<'GNI_EOF'

# [kmp-webrtc:aac] AAC decode + encode for Chromium branding on Android and iOS.
if (ffmpeg_branding != "Chrome" && (is_android || is_ios)) {
  ffmpeg_c_sources += [
    "libavcodec/aac/aacdec.c",
    "libavcodec/aac/aacdec_ac.c",
    "libavcodec/aac/aacdec_float.c",
    "libavcodec/aac/aacdec_lpd.c",
    "libavcodec/aac/aacdec_tab.c",
    "libavcodec/aac/aacdec_usac.c",
    "libavcodec/aac/aacdec_usac_mps212.c",
    "libavcodec/aac_ac3_parser.c",
    "libavcodec/aac_parser.c",
    "libavcodec/aacps_common.c",
    "libavcodec/aacps_float.c",
    "libavcodec/aacpsdsp_float.c",
    "libavcodec/aacsbr.c",
    "libavcodec/aactab.c",
    "libavcodec/adts_header.c",
    "libavcodec/cbrt_data.c",
    "libavcodec/cbrt_tablegen_common.c",
    "libavcodec/kbdwin.c",
    "libavcodec/sbrdsp.c",
    "libavcodec/sinewin.c",
    "libavcodec/aaccoder.c",
    "libavcodec/aacenc.c",
    "libavcodec/aacenc_is.c",
    "libavcodec/aacenc_tns.c",
    "libavcodec/aacenctab.c",
    "libavcodec/aacencdsp.c",
    "libavcodec/aacpsy.c",
    "libavcodec/psymodel.c",
    "libavcodec/lpc.c",
    "libavcodec/audio_frame_queue.c",
    "libavutil/lls.c",
  ]
}

# [kmp-webrtc:aac] arm64 NEON DSP (Android arm64, iOS device + simulator).
if (ffmpeg_branding != "Chrome" && (is_android || is_ios) &&
    (current_cpu == "arm64" || current_cpu == "arm64e")) {
  ffmpeg_c_sources += [
    "libavcodec/aarch64/aacpsdsp_init_aarch64.c",
    "libavcodec/aarch64/sbrdsp_init_aarch64.c",
    "libavcodec/aarch64/aacencdsp_init.c",
  ]
  ffmpeg_gas_sources += [
    "libavcodec/aarch64/autorename_libavcodec_aarch64_aacpsdsp_neon.S",
    "libavcodec/aarch64/autorename_libavcodec_aarch64_sbrdsp_neon.S",
    "libavcodec/aarch64/autorename_libavcodec_aarch64_aacencdsp_neon.S",
  ]
}

# [kmp-webrtc:aac] armv7 NEON DSP.
if (ffmpeg_branding != "Chrome" && is_android && current_cpu == "arm" &&
    arm_use_neon) {
  ffmpeg_c_sources += [
    "libavcodec/arm/aacpsdsp_init_arm.c",
    "libavcodec/arm/sbrdsp_init_arm.c",
  ]
  ffmpeg_gas_sources += [
    "libavcodec/arm/aacpsdsp_neon.S",
    "libavcodec/arm/sbrdsp_neon.S",
  ]
}

# [kmp-webrtc:aac] x86_64 DSP init + assembly.
if (ffmpeg_branding != "Chrome" && is_android && current_cpu == "x64") {
  ffmpeg_c_sources += [
    "libavcodec/x86/lpc_init.c",
    "libavcodec/x86/autorename_libavcodec_x86_aacpsdsp_init.c",
    "libavcodec/x86/autorename_libavcodec_x86_sbrdsp_init.c",
    "libavcodec/x86/aacencdsp_init.c",
  ]
  ffmpeg_asm_sources += [
    "libavcodec/x86/aacpsdsp.asm",
    "libavcodec/x86/autorename_libavcodec_x86_sbrdsp.asm",
    "libavcodec/x86/aacencdsp.asm",
    "libavcodec/x86/autorename_libavcodec_x86_lpc.asm",
  ]
}
GNI_EOF
fi
grep -q "$MARKER" "$GNI" || die "could not add AAC sources to $GNI"

echo ">>> Opting the AAC wrapper out of the unsafe-buffers check"
UNSAFE="$SRC/unsafe_buffers_paths.txt"
[ -f "$UNSAFE" ] || die "$UNSAFE not found"
grep -qx -- "-modules/audio_coding/codecs/aac/" "$UNSAFE" || \
  printf '\n# [%s] AAC codec wraps raw ffmpeg/byte buffers.\n-modules/audio_coding/codecs/aac/\n' "$MARKER" >> "$UNSAFE"
grep -qx -- "-modules/audio_coding/codecs/aac/" "$UNSAFE" || die "could not update $UNSAFE"

echo ">>> FFmpeg AAC enabled"
