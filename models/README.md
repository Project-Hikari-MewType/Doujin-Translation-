# Manga Image Translator - ONNX Models Export

This directory contains scripts to export the original PyTorch models from `manga-image-translator` to ONNX format, optimizing them for mobile deployment on Android.

## Prerequisites

1.  Make sure you are in the `models` directory:
    ```bash
    cd manga-image-translator\models\
    ```
2.  Install the required dependencies:
    ```bash
    pip install torch torchvision onnx onnxruntime onnxruntime-tools numpy opencv-python
    ```

## Model Checkpoints

The export scripts will **automatically download** the necessary base PyTorch model checkpoints into the current directory when executed. You don't need to manually download them.

## Exporting Models

Run the following scripts one by one to export each model.

### 1. Comic Text Detector (CTD)
Exports the ComicTextDetector object detection model.
```bash
python export_ctd_onnx.py
```
- **Downloads:** `comictextdetector.pt` and `comictextdetector.pt.onnx`
- **Output:** `comictextdetector.onnx`
- **Expected Size:** ~113 MB

### 2. CTC OCR Model
Exports the 48px CTC OCR recognition model.
```bash
python export_ocr_ctc_onnx.py
```
- **Downloads:** `ocr-ctc.zip` (extracts `ocr-ctc.ckpt` and `alphabet-all-v5.txt`)
- **Output:** `ocr_48px_ctc.onnx`
- **Expected Size:** ~85 MB

### 3. AOT-GAN Inpainting
Exports the AOT-GAN model used for redrawing missing backgrounds.
```bash
python export_aot_onnx.py
```
- **Downloads:** `inpainting.ckpt`
- **Output:** `aot_generator.onnx`
- **Expected Size:** ~150 MB

### 4. Latin OCR (PP-OCRv5 Latin)
Downloads the PP-OCRv5 Latin recognition model (official ONNX export).
```bash
bash download_latin_ocr.sh
```
- **Downloads:** `ocr_latin_ctc.onnx` directly into `app/src/main/assets/models/`
- **Dictionary:** `app/src/main/assets/models/latin_ocr_dict.txt` (bundled in the repository, 838 classes)
- **Expected Size:** ~7.7 MB
- **Coverage:** English and other Latin-script languages, including accented characters and extended punctuation. The Comic Latin OCR mode reuses this same model with comic-tuned preprocessing.

### 5. PP-OCRv6 Multilingual OCR (Alternative)
Downloads the official PP-OCRv6 small recognition model (~21 MB) and extracts its
18,708-character dictionary (Japanese, Simplified/Traditional Chinese, English,
Latin script, punctuation, and emoji). Both files are bundled in the app assets.

```bash
bash download_ppocrv6_ocr.sh
```
- **Downloads:** `ocr_v6_rec.onnx` and `ppocrv6_dict.txt` into `app/src/main/assets/models/`
- **Expected Size:** ~21 MB model + ~75 KB dictionary
- **Coverage:** Japanese, Chinese, English, and other languages in the PP-OCRv6 dictionary. Auto-selected for Chinese sources; also selectable manually in Settings.


### 5. Manga-OCR (ViT + RoBERTa)
Exports the state-of-the-art Manga-OCR model into split Vision Transformer encoder and RoBERTa autoregressive decoder ONNX graphs.
- **Components:**
  - `manga_ocr_encoder.onnx` (ViT patch embedding & 12 transformer encoder blocks) ~343 MB
  - `manga_ocr_decoder.onnx` (RoBERTa cross-attention autoregressive decoder) ~117 MB
  - `manga_ocr_vocab.txt` (6,145 Japanese WordPiece tokens) ~165 KB

## Quantization (Optional but Recommended for Mobile Storage)

Mobile apps benefit greatly from smaller model sizes. We provide a script to apply INT8 dynamic quantization to the exported ONNX models.
```bash
python quantize_models.py
```
- **Input:** `comictextdetector.onnx`, `ocr_48px_ctc.onnx`, `aot_generator.onnx`
- **Output:** `comictextdetector_int8.onnx`, `ocr_48px_ctc_int8.onnx`, `aot_generator_int8.onnx`
- **Size Reduction:** Typically ~75% reduction (e.g., AOT goes from 150MB to ~40MB).

## Android App Deployment

1. Take the `.onnx` files and vocabulary files.
2. Copy them to your Android project's `app/src/main/assets/models/` directory or push directly to device storage (`/sdcard/Android/data/com.yuu18id.mangatranslator/files/models/`).
3. Ensure `alphabet-all-v5.txt` and `manga_ocr_vocab.txt` are in `app/src/main/assets/models/`.
4. Use the ONNX Runtime Android library in your app to load and infer these models!

## Models intentionally not bundled

**Sugoi V4 (ja-en)** is a Japanese-to-English CTranslate2/MarianMT model. It is
neither a GGUF file nor an ONNX recognizer, so the on-device engines in this app
(llama.cpp for translation, ONNX Runtime for OCR) cannot load it. Manga-OCR plus a
GGUF translator already covers the Japanese-to-target path, so Sugoi is skipped
rather than shipped as a broken download.

**MangaLMM** (hal-utokyo) is a Qwen2.5-VL-7B vision-language model (~16.6 GB
safetensors, Transformers only). There is no GGUF/ONNX export and it needs a
VLM runtime that llama.cpp does not provide, so it is not usable on 4-10 GB
Android devices.
