#!/usr/bin/env bash
# Downloads the PP-OCRv5 Latin recognition models used by Latin OCR.
#
#  - ocr_latin_ctc.onnx : PP-OCRv5 Latin mobile CTC (~8 MB, bundled)
#  - ocr_latin_server.onnx : PP-OCRv5 server CTC (~85 MB, highest accuracy).
#    The server model is optional; the app shows a clear error if it is missing.
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
DEST_DIR="$ROOT_DIR/app/src/main/assets/models"

# name|url
MODELS=(
  "ocr_latin_ctc.onnx|https://huggingface.co/PaddlePaddle/latin_PP-OCRv5_mobile_rec_onnx/resolve/main/inference.onnx"
  "ocr_latin_server.onnx|https://huggingface.co/twmht/PP-OCRv5_server_rec_onnx/resolve/main/inference.onnx"
)

mkdir -p "$DEST_DIR"

for entry in "${MODELS[@]}"; do
    NAME="${entry%%|*}"
    URL="${entry#*|}"
    DEST_FILE="$DEST_DIR/$NAME"

    if [[ -f "$DEST_FILE" && -s "$DEST_FILE" ]]; then
        echo "[EXISTS] $DEST_FILE ($(du -h "$DEST_FILE" | cut -f1))"
        continue
    fi

    echo "[DOWNLOAD] $URL"
    curl -L --fail --retry 3 --retry-delay 2 -o "$DEST_FILE" "$URL"
    echo "[DONE] $DEST_FILE ($(du -h "$DEST_FILE" | cut -f1))"
done

echo "[NOTE] latin_ocr_dict.txt and latin_ocr_server_dict.txt are bundled in the repository."
