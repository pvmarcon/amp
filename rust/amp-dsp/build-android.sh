#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
OUT_DIR="${SCRIPT_DIR}/../../app/src/main/jniLibs"

if ! command -v cargo-ndk >/dev/null 2>&1; then
  echo "Error: cargo-ndk is not installed. Install it with: cargo install cargo-ndk" >&2
  exit 1
fi

mkdir -p "${OUT_DIR}"

cargo ndk \
  --manifest-path "${SCRIPT_DIR}/Cargo.toml" \
  -t arm64-v8a \
  -t armeabi-v7a \
  -o "${OUT_DIR}" \
  build --release

echo "Built amp_dsp native libraries into ${OUT_DIR}"
