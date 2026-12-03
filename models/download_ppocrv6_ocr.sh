#!/usr/bin/env bash
# Downloads the PP-OCRv6 multilingual recognition model used by the optional
# PP-OCRv6 OCR engine, and extracts its character dictionary from the official
# inference.yml.
#
#  - ocr_v6_rec.onnx  : PP-OCRv6 small multilingual CTC recognizer (~21 MB).
#  - ppocrv6_dict.txt : 18,708-character dictionary (JP/ZH/EN/Latin) used by the
#                       CTC decoder, prefixed with <PAD> and suffixed with a space
#                       to match the model's 18,710 output classes.
#
# Both files are already bundled in the repository assets; this script is mainly
# useful for re-downloading or refreshing them.
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
DEST_DIR="$ROOT_DIR/app/src/main/assets/models"
NAME="ocr_v6_rec.onnx"
URL="https://huggingface.co/PaddlePaddle/PP-OCRv6_small_rec_onnx/resolve/main/inference.onnx"
YML_URL="https://huggingface.co/PaddlePaddle/PP-OCRv6_small_rec_onnx/raw/main/inference.yml"
DEST_FILE="$DEST_DIR/$NAME"
DICT_FILE="$DEST_DIR/ppocrv6_dict.txt"

mkdir -p "$DEST_DIR"

if [[ -f "$DEST_FILE" && -s "$DEST_FILE" && -f "$DICT_FILE" && -s "$DICT_FILE" ]]; then
    echo "[EXISTS] $DEST_FILE ($(du -h "$DEST_FILE" | cut -f1))"
    echo "[EXISTS] $DICT_FILE ($(du -h "$DICT_FILE" | cut -f1))"
    exit 0
fi

echo "[DOWNLOAD] $URL"
curl -L --fail --retry 3 --retry-delay 2 -o "$DEST_FILE" "$URL"

echo "[DICTIONARY] $YML_URL"
TMP_YML="$(mktemp)"
trap 'rm -f "$TMP_YML"' EXIT
curl -L --fail --retry 3 --retry-delay 2 -o "$TMP_YML" "$YML_URL"

python3 - "$TMP_YML" "$DICT_FILE" <<'PY'
import sys
import yaml

yml_path, out_path = sys.argv[1], sys.argv[2]
data = yaml.safe_load(open(yml_path, encoding="utf-8"))
chars = data["PostProcess"]["character_dict"]
with open(out_path, "w", encoding="utf-8") as f:
    f.write("<PAD>\n")
    for c in chars:
        f.write(c + "\n")
    f.write(" \n")
print(f"[DONE] {out_path} ({len(chars) + 2} lines)")
PY

echo "[DONE] $DEST_FILE ($(du -h "$DEST_FILE" | cut -f1))"
