#!/usr/bin/env bash
# Downloads the PP-OCRv5 Latin recognition model used by Latin OCR.
#
#  - ocr_latin_ctc.onnx : PP-OCRv5 Latin mobile CTC (~8 MB, bundled).
#    The mobile model is the recommended on-device recognizer for Latin-script
#    text; it is already included in the repository assets, so this script is
#    mainly useful for re-downloading or refreshing it.
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
DEST_DIR="$ROOT_DIR/app/src/main/assets/models"
NAME="ocr_latin_ctc.onnx"
URL="https://huggingface.co/PaddlePaddle/latin_PP-OCRv5_mobile_rec_onnx/resolve/main/inference.onnx"
DEST_FILE="$DEST_DIR/$NAME"

mkdir -p "$DEST_DIR"

if [[ -f "$DEST_FILE" && -s "$DEST_FILE" ]]; then
    echo "[EXISTS] $DEST_FILE ($(du -h "$DEST_FILE" | cut -f1))"
    exit 0
fi

echo "[DOWNLOAD] $URL"
curl -L --fail --retry 3 --retry-delay 2 -o "$DEST_FILE" "$URL"
echo "[DONE] $DEST_FILE ($(du -h "$DEST_FILE" | cut -f1))"
echo "[NOTE] latin_ocr_dict.txt is bundled in the repository."
