#!/usr/bin/env bash
# Downloads the PP-OCRv5 Latin recognition model used by Latin OCR.
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
DEST_DIR="$ROOT_DIR/app/src/main/assets/models"
DEST_FILE="$DEST_DIR/ocr_latin_ctc.onnx"
URL="https://huggingface.co/PaddlePaddle/latin_PP-OCRv5_mobile_rec_onnx/resolve/main/inference.onnx"

mkdir -p "$DEST_DIR"

if [[ -f "$DEST_FILE" && -s "$DEST_FILE" ]]; then
    echo "[EXISTS] $DEST_FILE ($(du -h "$DEST_FILE" | cut -f1))"
    exit 0
fi

echo "[DOWNLOAD] $URL"
curl -L --fail --retry 3 --retry-delay 2 -o "$DEST_FILE" "$URL"
echo "[DONE] $DEST_FILE ($(du -h "$DEST_FILE" | cut -f1))"
