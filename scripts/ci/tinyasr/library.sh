#!/usr/bin/env bash
# Builds libxgramasr.so (TinyASR, speech to text on the phone) for one APK, from the pinned source, and puts it where
# Gradle packs it: app/src/main/jniLibs/<abi>/. Runs before the Gradle build, unless the workflow has it in its cache.
#
# Env: XGRAM_FLAVOR (arm64 | arm32 | x64), ANDROID_NDK_ROOT (install-android-sdk.sh sets it); Rust from rustup
set -euo pipefail
. "$(dirname "${BASH_SOURCE[0]}")/../lib.sh"
require_env XGRAM_FLAVOR ANDROID_NDK_ROOT

# The same commit as TINYASR_COMMIT in .github/workflows/xgram-tinyasr.yml, where it was measured
commit=39021c5372df3d311c9968583c60331e03ab097b

case "$XGRAM_FLAVOR" in
  arm64) abi=arm64-v8a ;;
  arm32) abi=armeabi-v7a ;;
  x64) abi=x86_64 ;;
  *) die "XGRAM_FLAVOR must be arm64, arm32 or x64, got: $XGRAM_FLAVOR" ;;
esac
grep -q "$commit" "$XGRAM_ROOT/.github/workflows/xgram-tinyasr.yml" || die "xgram-tinyasr.yml measures another commit of tinyasr."

work=${RUNNER_TEMP:-$(mktemp -d)}/tinyasr
rm -rf -- "$work"
mkdir -p "$work/source"

# Its code only: the repository also holds 1.4 GB of models
export GIT_LFS_SKIP_SMUDGE=1
git -C "$work/source" init -q
git -C "$work/source" remote add origin https://github.com/dkaraush/tinyasr
git -C "$work/source" sparse-checkout set --no-cone /src/ /include/ /Cargo.toml /README.md /LICENSE
git -C "$work/source" fetch -q --depth 1 --filter=blob:none origin "$commit"
git -C "$work/source" checkout -q --detach FETCH_HEAD
[[ "$(git -C "$work/source" rev-parse HEAD)" == "$commit" ]] || die "Another commit of tinyasr than $commit."

version=$(grep '^version.rust=' "$XGRAM_ROOT/version.properties" | cut -d= -f2)
rust=$(rustc "+$version" --print sysroot)
XGRAM_SPEECH_ABI=$abi bash "$XGRAM_ROOT/scripts/ci/tinyasr/build.sh" "$work/source" "$rust" "$ANDROID_NDK_ROOT" "$work/out"

to=$XGRAM_ROOT/app/src/main/jniLibs/$abi
mkdir -p "$to"
cp "$work/out/so/$abi/libxgramasr.so" "$to/"
log "Speech library: $(stat -c %s "$to/libxgramasr.so") bytes for $abi."
rm -rf -- "$work"
