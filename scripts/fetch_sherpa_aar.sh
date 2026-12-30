#!/usr/bin/env bash
set -euo pipefail

AAR_URL="https://github.com/k2-fsa/sherpa-onnx/releases/download/v2.0.4/sherpa-onnx-static-link-onnxruntime-2.0.4.aar"
OUT_DIR="app/libs"
OUT_FILE="${OUT_DIR}/sherpa-onnx-2.0.4.aar"
MIN_BYTES=20000000

mkdir -p "${OUT_DIR}"

if [[ -f "${OUT_FILE}" ]]; then
  FILE_SIZE=$(wc -c < "${OUT_FILE}")
  if [[ "${FILE_SIZE}" -ge "${MIN_BYTES}" ]]; then
    echo "sherpa-onnx AAR already present: ${OUT_FILE} (${FILE_SIZE} bytes)"
    exit 0
  fi
fi

echo "Downloading ${AAR_URL} -> ${OUT_FILE} ..."
curl -fSL --retry 3 --retry-delay 2 -o "${OUT_FILE}.tmp" "${AAR_URL}"
mv "${OUT_FILE}.tmp" "${OUT_FILE}"

FILE_SIZE=$(wc -c < "${OUT_FILE}")
if [[ "${FILE_SIZE}" -lt "${MIN_BYTES}" ]]; then
  echo "ERROR: Downloaded AAR is unexpectedly small (${FILE_SIZE} bytes)" >&2
  rm -f "${OUT_FILE}"
  exit 1
fi
echo "Downloaded ${OUT_FILE} (${FILE_SIZE} bytes)"
