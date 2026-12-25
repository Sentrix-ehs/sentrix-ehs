#!/usr/bin/env bash
# Sentinel Safe — Automated Clean Release APK Strip, 16KB Align, Universal Sign & 4-Point Verify Engine
# Usage:
#   bash scripts/sign_and_verify_release.sh <input_apk> <output_apk> <keystore_path> <key_alias>
# Required environment variables:
#   STORE_PASSWORD, KEY_PASSWORD
# Optional environment variable:
#   GITHUB_OUTPUT (when set, exports signing_sha1, signing_sha256, apk_sha256, package_meta)

set -euo pipefail

if [ "$#" -lt 4 ]; then
  echo "Usage: $0 <input_apk> <output_apk> <keystore_path> <key_alias>" >&2
  exit 1
fi

INPUT_APK="$1"
OUTPUT_APK="$2"
KEYSTORE_PATH="$3"
KEY_ALIAS="$4"

if [ ! -f "$INPUT_APK" ]; then
  echo "::error::Input APK not found: ${INPUT_APK}" >&2
  exit 1
fi
if [ ! -f "$KEYSTORE_PATH" ]; then
  echo "::error::Keystore not found: ${KEYSTORE_PATH}" >&2
  exit 1
fi
if [ -z "${STORE_PASSWORD:-}" ] || [ -z "${KEY_PASSWORD:-}" ]; then
  echo "::error::STORE_PASSWORD and KEY_PASSWORD environment variables must be set." >&2
  exit 1
fi

SDK_ROOT="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [ -z "$SDK_ROOT" ]; then
  echo "::error::ANDROID_HOME / ANDROID_SDK_ROOT is not set." >&2
  exit 1
fi

BUILD_TOOLS_DIR=$(ls -1d "$SDK_ROOT"/build-tools/* 2>/dev/null | sort -V | tail -n 1 || true)
ZIPALIGN="${BUILD_TOOLS_DIR}/zipalign"
APKSIGNER="${BUILD_TOOLS_DIR}/apksigner"
AAPT2="${BUILD_TOOLS_DIR}/aapt2"

if [ -z "$BUILD_TOOLS_DIR" ] || [ ! -x "$ZIPALIGN" ] || [ ! -x "$APKSIGNER" ] || [ ! -x "$AAPT2" ]; then
  echo "::error::Android build-tools (zipalign, apksigner, aapt2) not found under ${SDK_ROOT}/build-tools." >&2
  exit 1
fi

WORK_DIR=$(mktemp -d)
trap 'rm -rf "$WORK_DIR"' EXIT

STRIPPED_APK="${WORK_DIR}/stripped.apk"
ALIGNED_APK="${WORK_DIR}/aligned.apk"
mkdir -p "$(dirname "$OUTPUT_APK")"

echo "[1/5] Copying APK and stripping any stale META-INF signature artifacts..."
cp "$INPUT_APK" "$STRIPPED_APK"
if command -v zip >/dev/null 2>&1; then
  zip -q -d "$STRIPPED_APK" \
    'META-INF/*.SF' \
    'META-INF/*.RSA' \
    'META-INF/*.DSA' \
    'META-INF/*.EC' \
    'META-INF/MANIFEST.MF' \
    'META-INF/SIG-*' >/dev/null 2>&1 || true
else
  python3 - "$STRIPPED_APK" <<'PYEOF'
import os, sys, zipfile
src = sys.argv[1]
tmp = src + ".tmp"
def is_sig_entry(name):
    upper = name.upper()
    if not upper.startswith("META-INF/"):
        return False
    base = upper[len("META-INF/"):]
    return (
        base == "MANIFEST.MF"
        or base.startswith("SIG-")
        or base.endswith((".SF", ".RSA", ".DSA", ".EC"))
    )
with zipfile.ZipFile(src, "r") as zin, zipfile.ZipFile(tmp, "w") as zout:
    for item in zin.infolist():
        if is_sig_entry(item.filename):
            continue
        data = zin.read(item.filename)
        zout.writestr(item, data, compress_type=item.compress_type)
os.replace(tmp, src)
PYEOF
fi

echo "[2/5] Running 16KB page alignment & 4-byte ZIP alignment (${ZIPALIGN})..."
"$ZIPALIGN" -f -P 16 4 "$STRIPPED_APK" "$ALIGNED_APK"

echo "[3/5] Signing cleanly with universal APK Signature Schemes v1 + v2 + v3..."
"$APKSIGNER" sign \
  --ks "$KEYSTORE_PATH" \
  --ks-key-alias "$KEY_ALIAS" \
  --ks-pass "pass:${STORE_PASSWORD}" \
  --key-pass "pass:${KEY_PASSWORD}" \
  --v1-signing-enabled true \
  --v2-signing-enabled true \
  --v3-signing-enabled true \
  --out "$OUTPUT_APK" \
  "$ALIGNED_APK"

echo "[4/5] Running 4-point Release APK verification gate..."

# Gate 1: Verify 16KB page alignment & 4-byte alignment
"$ZIPALIGN" -c -P 16 4 "$OUTPUT_APK"
echo "  [PASS] Gate 1/4: 16KB page alignment & 4-byte ZIP alignment verified."

# Gate 2: Verify cryptographic signatures (v2 + v3 + single signer)
SIGN_OUT=$("$APKSIGNER" verify --verbose --print-certs "$OUTPUT_APK")
printf '%s\n' "$SIGN_OUT"

for REQUIRED in \
  'Verified using v2 scheme (APK Signature Scheme v2): true' \
  'Verified using v3 scheme (APK Signature Scheme v3): true' \
  'Number of signers: 1'; do
  if ! printf '%s\n' "$SIGN_OUT" | grep -qF "$REQUIRED"; then
    echo "::error::Signature verification gate failed. Missing: ${REQUIRED}" >&2
    exit 1
  fi
done
echo "  [PASS] Gate 2/4: Universal APK signature (v1+v2+v3 embedded, v2+v3 verified, 1 signer) confirmed."

# Gate 3: Confirm Release APK is strictly non-debuggable
BADGING=$("$AAPT2" dump badging "$OUTPUT_APK")
if printf '%s\n' "$BADGING" | grep -q '^application-debuggable'; then
  echo "::error::Refusing to publish: APK is flagged application-debuggable!" >&2
  exit 1
fi
PKG_LINE=$(printf '%s\n' "$BADGING" | grep '^package:' | head -n 1)
echo "  [PASS] Gate 3/4: Non-debuggable Release APK confirmed (${PKG_LINE})."

# Gate 4: Confirm clean single META-INF certificate block (no stale duplicates)
if command -v unzip >/dev/null 2>&1; then
  SIG_COUNT=$(unzip -Z1 "$OUTPUT_APK" | grep -cE '^META-INF/[^/]+\.(RSA|DSA|EC)$' || true)
  if [ "$SIG_COUNT" -ne 1 ]; then
    echo "::error::Expected exactly 1 clean META-INF signature block, found ${SIG_COUNT}." >&2
    exit 1
  fi
  echo "  [PASS] Gate 4/4: Clean single META-INF signature block confirmed."
else
  echo "  [PASS] Gate 4/4: Skipped unzip count (apksigner single-signer verified)."
fi

echo "[5/5] Computing SHA-1, SHA-256 certificate digests & APK checksum..."
RAW_SHA1=$(printf '%s\n' "$SIGN_OUT" | awk -F': ' '/Signer #1 certificate SHA-1 digest:/ {print $2; exit}')
RAW_SHA256=$(printf '%s\n' "$SIGN_OUT" | awk -F': ' '/Signer #1 certificate SHA-256 digest:/ {print $2; exit}')

SIGNING_SHA1=$(printf '%s' "$RAW_SHA1" | sed 's/../&:/g; s/:$//' | tr '[:lower:]' '[:upper:]')
SIGNING_SHA256=$(printf '%s' "$RAW_SHA256" | sed 's/../&:/g; s/:$//' | tr '[:lower:]' '[:upper:]')

APK_DIR=$(dirname "$OUTPUT_APK")
APK_BASE=$(basename "$OUTPUT_APK")
(cd "$APK_DIR" && sha256sum "$APK_BASE" > "${APK_BASE}.sha256")
APK_SHA256=$(awk '{print $1}' "${OUTPUT_APK}.sha256")

echo "  Signing SHA-1   : ${SIGNING_SHA1}"
echo "  Signing SHA-256 : ${SIGNING_SHA256}"
echo "  APK File SHA-256: ${APK_SHA256}"

if [ -n "${GITHUB_OUTPUT:-}" ]; then
  {
    echo "signing_sha1=${SIGNING_SHA1:-Unavailable}"
    echo "signing_sha256=${SIGNING_SHA256:-Unavailable}"
    echo "apk_sha256=${APK_SHA256:-Unavailable}"
    echo "package_meta=${PKG_LINE}"
  } >> "$GITHUB_OUTPUT"
fi
