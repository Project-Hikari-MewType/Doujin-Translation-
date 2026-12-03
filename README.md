# Manga Translator Android

[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.0-purple.svg?style=flat&logo=kotlin)](https://kotlinlang.org)
[![Android](https://img.shields.io/badge/Android-SDK%2026%2B-green.svg?style=flat&logo=android)](https://developer.android.com)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-blue.svg?style=flat&logo=jetpackcompose)](https://developer.android.com/jetpack/compose)
[![ONNX Runtime](https://img.shields.io/badge/ONNX%20Runtime-Mobile-orange.svg?style=flat&logo=onnx)](https://onnxruntime.ai)
[![License](https://img.shields.io/badge/License-GPL%20v3-red.svg?style=flat)](LICENSE)

Native Android application based on [zyddnys/manga-image-translator](https://github.com/zyddnys/manga-image-translator), providing on-device AI manga translation, interactive text bubble correction, manual typesetting adjustment, and chapter batch processing powered by ONNX Runtime Mobile, OpenCV, and Jetpack Compose (Material Design 3).

Optimized for translating raw manga and comics on mobile devices with comic-grade typesetting and neural inpainting. The source language is configurable (Japanese by default, or auto-detect), and translations can target **English and other languages**. On-device OCR includes a Japanese manga pipeline and a dedicated Latin OCR model for English and other Latin-script comics.

> [!WARNING]
> ### Disclaimer
> * **Hardware Requirements:** Running deep learning models directly on-device requires sufficient RAM and CPU processing. Performance depends on device specifications.
> * **Source Language Specialization:** The source language is selectable in Settings and on the Translate/Batch screens. Japanese sources use Manga-OCR or the Japanese CTC recognizer. English and other Latin-script sources automatically use the dedicated Latin OCR model (PP-OCRv5) with left-to-right reading order. Non-Latin, non-Japanese sources fall back to the general CTC recognizer, so accuracy may be lower for those languages.
> * **Edge Cases:** Highly distorted handwritten script, dense sound effects (SFX), or degraded low-resolution scans may require manual adjustment via the built-in interactive editors.

---

## Showcase

### Before & After Translation

<div align="center">
  <table>
    <tr>
      <th align="center" width="50%">Raw</th>
      <th align="center" width="50%">Translated & Typeset</th>
    </tr>
    <tr>
      <td align="center">
        <!-- Place your raw manga sample image at docs/assets/before_translate.png -->
        <img src="docs/assets/before_translate.png" alt="Original Raw Japanese Manga" width="100%" />
      </td>
      <td align="center">
        <!-- Place your translated manga output image at docs/assets/after_translate.png -->
        <img src="docs/assets/after_translate.png" alt="Translated Manga Page Output" width="100%" />
      </td>
    </tr>
  </table>
</div>

### Interactive Features & Workflow

<div align="center">
  <table>
    <tr>
      <th align="center" width="33.3%">Review Text Bubbles</th>
      <th align="center" width="33.3%">Edit Text & Bubbles</th>
      <th align="center" width="33.3%">Batch Chapter Translation</th>
    </tr>
    <tr>
      <td align="center">
        <!-- Place your Review Text Bubbles screenshot at docs/assets/review_text_bubbles.png -->
        <img src="docs/assets/review_text_bubbles.png" alt="Review Text Bubbles Editor" width="100%" />
      </td>
      <td align="center">
        <!-- Place your Edit Text & Bubbles screenshot at docs/assets/edit_text_bubbles.png -->
        <img src="docs/assets/edit_text_bubbles.png" alt="Edit Text & Bubbles Editor" width="100%" />
      </td>
      <td align="center">
        <!-- Place your Batch Translation screenshot at docs/assets/batch_translate.png -->
        <img src="docs/assets/batch_translate.png" alt="Batch Chapter Translation" width="100%" />
      </td>
    </tr>
    <tr>
      <td align="center"><sub>Adjust detection boundaries, add missed speech bubbles, or discard SFX boxes with pinch-zoom support.</sub></td>
      <td align="center"><sub>Interactive text editing, font size stepper, alignment, bold/italic, and comic font selector (Wild Words / Badaboom BB).</sub></td>
      <td align="center"><sub>Multi-page queue processing with automatic sorting, live stage indicators, and chapter album organization.</sub></td>
    </tr>
  </table>
</div>

---

## Key Features

### 1. On-Device AI Pipeline
* **Comic Text Detection (CTD):** Deep learning segmentation to identify dialogue bubbles, rectangular narrative boxes, and panel textlines across complex layouts.
* **Multi-Engine OCR Support:**
  * **48px CTC OCR (Lightweight & Fast):** CRNN-based Japanese text recognition optimized for mobile performance. It is the default fallback for non-Latin, non-Japanese sources.
  * **Latin OCR (PP-OCRv5):** Dedicated recognizer for English and other Latin-script text, covering accented characters, digits, and punctuation with horizontal left-to-right reading.
  * **Latin Comic OCR (PP-OCRv5 Comic):** Same PP-OCRv5 recognizer with comic-aware preprocessing (dark speech-bubble inversion and mild contrast enhancement) tuned for doujin, manga, and comic lettering. Latin-script sources use this mode automatically unless a Latin OCR option is explicitly selected.
  * **PP-OCRv6 Multilingual OCR (Alternative):** 2026 PaddleOCR recognizer with an 18,700-character dictionary covering Japanese, Simplified/Traditional Chinese, English, and Latin script. Auto-selected for Chinese sources, and available as a manual option in Settings. Lightweight (~21 MB) and runs on-device.
  * **Manga-OCR (Full-Precision ViT + RoBERTa):** Vision Transformer encoder paired with an autoregressive RoBERTa decoder, delivering maximum accuracy on stylized Japanese manga typography, handwriting, and complex Kanji/Kana layouts.
* **Configurable Source Language:** Pick the source language (Japanese by default) or **Auto-detect** in Settings or directly on the Translate/Batch screens. Japanese sources use Manga-OCR and right-to-left reading order; Latin-script sources automatically use Latin OCR and left-to-right reading order; other sources fall back to CTC OCR.
* **AOT-GAN Inpainting:** Neural image inpainting that removes original Japanese text strokes while preserving background artwork and screentones.

### 2. Interactive Bubble Review & Text Editing
* **Review Text Bubbles (`Review & Translate`):**
  * Interactive canvas with smooth pinch-to-zoom, pan, and double-tap gestures.
  * Add custom bounding boxes over missed dialogue bubbles.
  * Move and resize detection boundaries using corner drag handles.
  * Remove unwanted bounding boxes or ignore stylized sound effects (SFX).
* **Edit Text & Bubbles (`Customize Comic Text`):**
  * Real-time text block inspector directly over the inpainted image.
  * Modify translated dialogue text manually.
  * Select comic font family (**Wild Words** for standard dialogue, **Badaboom BB** for shouting/action).
  * Adjust font size with increment/decrement steppers.
  * Adjust text styling (Bold, Italic) and text alignment (Left, Center, Right).
  * Reposition and resize text rendered areas with live canvas updates.
  * Save modifications directly back to the database and update stored image files.

### 3. Batch Chapter Translation
* Select multiple manga pages from device storage or gallery.
* Automatic filename sorting for correct chapter page ordering.
* Sequential pipeline processing with live stage progress indicators.
* Page-level text bubble review and individual text editing for completed pages.
* **Folder import:** Pick a folder with the Android system folder browser (SAF) and every image inside is imported recursively in natural filename order. No broad storage permission is required for the picked folder.
* Chapter album grouping in the gallery database with multi-page reader support.

### 4. Translation Engines
* Cloud API integration: **Claude**, **GLM**, **DeepL**, **Google Gemini**, **OpenAI**, **DeepSeek**, **Groq**, **OpenRouter**, and **Naver Papago**.
* Encrypted local storage for provider API keys.
* **Local AI (Offline):** Download a GGUF model once from Hugging Face and translate entirely on-device with llama.cpp. Nineteen curated models are offered — all uncensored ones fit 4–10 GB RAM (largest needs 10 GB). Every model translates Japanese, Chinese, or English dialogue (including explicit/NSFW words) into natural Indonesian without refusing:
  * **HY-MT1.5 1.8B** — translation specialist, fast and low RAM (default).
  * **Sailor2 1B Chat** - smallest Sailor2 chat, 4 GB RAM, multilingual (JA/ZH/SEA).
  * **LFM2.5 1.2B Kimi Thinking (Uncensored)** - smallest uncensored model, very low RAM.
  * **HY-MT1.5 1.8B** - translation specialist, fast and low RAM (default).
  * **Sakura 1.5B** - Japanese to Chinese light-novel/galgame model, 6 GB RAM.
  * **Dolphin 3.0 Llama 3.2 3B** - uncensored, handles mature dialogue.
  * **Qwen3 4B Abliterated** - uncensored, fast and light.
  * **SakuraLLM 7B** - Japanese to Chinese light-novel/galgame specialist, 8 GB RAM.
  * **Qwen2.5 7B Abliterated** - uncensored, multilingual (JA/ZH/EN), 8 GB RAM.
  * **Dolphin 2.9 Llama 3 8B** - uncensored NSFW/mature-dialogue classic, 8 GB RAM.
  * **Dolphin 3.0 Llama 3.1 8B Abliterated** - uncensored 8B, mature/explicit dialogue, 8 GB RAM.
  * **Llama 3.1 8B Instruct Abliterated** - uncensored Llama 3.1 8B, 8 GB RAM.
  * **Gemma-4-E4B-it** - base instruct Gemma 4, strong multilingual, 8 GB RAM.
  * **Qwen3 8B Abliterated** - strongest multilingual uncensored 8B in this class, 8 GB RAM.
  * **Huihui-Qwen3-8B-abliterated-v2** - uncensored Qwen3 8B, strong translation quality, 8 GB RAM.
  * **Sailor2-8B-Chat-Uncensored** - uncensored 8B chat model tuned for Japanese/SEA languages, 8 GB RAM.
  * **Gemma-4-E4B-it-OBLITERATED** - uncensored 4B-effective Gemma 4, strong instruction following, 8 GB RAM.
  * **Yi 1.5 9B Abliterated** - uncensored 9B, best for Chinese (manhua) dialogue, 8 GB RAM.
  * **Gemma 2 9B Abliterated** - uncensored Gemma 2 9B, strong multilingual, 10 GB RAM.
  * **GLM-4 9B Abliterated** - uncensored 9B, strongest Chinese wording, 10 GB RAM.
* Models are stored in app-private storage and are not bundled in the APK. The Local AI engine requires a 64-bit device and Android 9 (API 28) or newer.
* OCR results are sent to the local model as numbered dialogue blocks. If a model skips a block, the translator retries that block individually; if a GGUF has no chat template, it falls back to raw prompt completion so OCR text is still translated.
* Fast re-translate capability to switch engines without re-running OCR and inpainting.

### 5. Gallery & Reader
* Chapter album grouping and single-page history cards.
* Instant toggle between the original source scan and translated output.
* Multi-select management with batch deletion.
* Native image sharing via Android system share sheet.

### 6. Comprehensive Localization
* Full multi-language user interface support:
  * English (Default)
  * Indonesian (Bahasa Indonesia)
  * Japanese (日本語)
  * Simplified Chinese (简体中文)

---

## Architecture

The application is built using Clean Architecture principles and MVVM pattern:

```text
┌───────────────────────────────────────────────────────────┐
│                    Presentation Layer                     │
│  Jetpack Compose • Material 3 • Navigation • ViewModels   │
│  Interactive Canvas Editors (Detection & Render Editors)  │
└─────────────────────────────┬─────────────────────────────┘
                              │
┌─────────────────────────────▼─────────────────────────────┐
│                       Domain Layer                        │
│   UseCases • Repository Interfaces • Pipeline Models      │
└─────────────────────────────┬─────────────────────────────┘
                              │
┌─────────────────────────────▼─────────────────────────────┐
│                        Data Layer                         │
│  ONNX Runtime • OpenCV • Room DB • DataStore • Retrofit   │
└───────────────────────────────────────────────────────────┘
```

* **UI Framework:** Jetpack Compose with Material Design 3
* **Dependency Injection:** Hilt
* **AI Runtime:** ONNX Runtime Mobile
* **Computer Vision:** OpenCV Android SDK
* **Image Loading:** Coil Compose
* **Local Storage:** Room Database (v3) & Jetpack DataStore Preferences
* **Asynchronous Operations:** Kotlin Coroutines & Flow

---

## Translation Pipeline Workflow

```mermaid
graph TD
    A[Manga Image] --> B[CTD Text Detection]
    B --> C{Review Mode Enabled?}
    C -- Yes --> D[Interactive Detection Editor]
    C -- No --> E[Spatial Clustering]
    D --> E
    E --> F[48px CTC OCR]
    F --> G[Textline Merger]
    G --> H[Translation Engine]
    H --> I[AOT Inpainting]
    I --> J[Canvas Typography Renderer]
    J --> K{Manual Edit Requested?}
    K -- Yes --> L[Interactive Typeset Editor]
    K -- No --> M[Final Translated Manga]
    L --> M
```

1. **Detection:** CTD produces text probability maps to isolate speech bubble coordinates.
2. **Review (Optional):** User inspects, adds, resizes, or removes detection boxes before OCR.
3. **OCR:** The selected source language determines the recognizer. Japanese uses Manga-OCR when enabled (otherwise the 48px Japanese CTC model); Chinese sources automatically use PP-OCRv6, which also covers Japanese and English when selected manually; English and other Latin-script sources automatically use the comic-tuned PP-OCRv5 Latin model, or the standard Latin model when explicitly chosen; other languages use the general CTC model.
4. **Textline Merging:** Merges disjointed vertical/horizontal textlines belonging to the same bubble.
5. **Translation:** Translates text via the configured translation engine.
6. **Inpainting:** AOT-GAN neural network cleans Japanese text strokes from the original image.
7. **Rendering & Typesetting:** Calculates line wrapping, applies white outlines, and draws text with CC Wild Words typeface.
8. **Typeset Editor (Optional):** User can fine-tune text alignment, font size, position, and wording.

---

## Build & Setup Instructions

### Prerequisites
* Android Studio Ladybug (2024.2.1+) or newer.
* JDK 17 or JDK 21.
* Android SDK: Compile SDK 35, Min SDK 26 (Android 8.0+).

### 1. Clone Repository
```bash
git clone https://github.com/Yuu18id/manga-image-translator-android.git
cd manga-image-translator-android
```

### 2. Model Assets Placement
Place required ONNX models, vocabularies, and dictionary files inside `app/src/main/assets/models/` or your device's external storage (`/sdcard/Android/data/com.yuu18id.mangatranslator/files/models/`):

```text
app/src/main/assets/
├── fonts/
│   ├── cc-wild-words-roman.ttf   # Standard dialogue font
│   └── BADABB__.TTF              # Shouting / action comic font
└── models/
    ├── alphabet-all-v5.txt       # CTC OCR dictionary
    ├── manga_ocr_vocab.txt       # Manga-OCR Japanese WordPiece vocabulary
    ├── ctd_detector.onnx         # Comic Text Detector
    ├── ocr_ctc_48px.onnx         # 48px Japanese CTC OCR
    ├── ocr_latin_ctc.onnx        # Latin OCR (PP-OCRv5 Mobile, English/Latin script)
    ├── latin_ocr_dict.txt        # Latin OCR character dictionary (838 classes)
    ├── aot_inpainter.onnx        # AOT-GAN Inpainting
    ├── manga_ocr_encoder.onnx    # Manga-OCR Vision Transformer (optional)
    └── manga_ocr_decoder.onnx    # Manga-OCR RoBERTa Autoregressive Decoder (optional)
```

Pre-converted models can be downloaded from the repository Releases section or exported from base PyTorch checkpoints using the conversion scripts in `models/`. The Latin OCR model can be fetched directly with `bash models/download_latin_ocr.sh`.

### 3. Build APK
```bash
# Verify compilation
./gradlew compileDebugKotlin

# Build Debug APK
./gradlew assembleDebug

# Build Release APK
./gradlew assembleRelease
```

Generated APK output directory:
* Debug: `app/build/outputs/apk/debug/app-debug.apk`
* Release: `app/build/outputs/apk/release/app-release.apk`

---

## Settings & Configuration

The application **Settings** screen provides configuration for:
* **OCR Engine:** Choose between **48px CTC OCR** (Fast & Lightweight), **Latin OCR** (PP-OCRv5 for English and Latin script, including accents), and **Manga-OCR** (Full-Precision Vision Transformer ViT + RoBERTa for complex Japanese fonts).
* **Source Language:** Select the input language or **Auto-detect**. Japanese (the default) enables Manga-OCR and right-to-left reading order; English and other Latin-script sources automatically use Latin OCR and left-to-right reading order; other non-Latin sources use the general CTC recognizer.
* **Translation Engine:** Select default provider (DeepL, Gemini, OpenAI, Groq, DeepSeek, OpenRouter, Papago) or **Local AI (Offline)**.
* **Local AI Models:** Download, select, or delete a GGUF model under **Local AI (Offline)** in Settings. Downloads show live progress and require free storage roughly equal to the model size.
* **Gallery Access:** The app requests full photo access using the Android 13/14 media permission model (`READ_MEDIA_IMAGES` and `READ_MEDIA_VISUAL_USER_SELECTED`), while the system Photo Picker remains available without full access.
* **API Keys:** Securely input and store provider keys.
* **Target Language:** Select default output language (English, etc.).
* **Storage Management:** View and clear translation cache and historical rendered image files.

---

## Acknowledgements

* **Base Project:** [zyddnys/manga-image-translator](https://github.com/zyddnys/manga-image-translator) for the original research, pipeline architecture, and training pipelines.
* **Manga-OCR:** [kha-white/manga-ocr](https://github.com/kha-white/manga-ocr) for the state-of-the-art Japanese manga Vision Transformer OCR model.
* **Latin OCR:** [PaddleOCR](https://github.com/PaddlePaddle/PaddleOCR) PP-OCRv5 Latin recognition model (Apache-2.0), using the official ONNX export.
* **PP-OCRv6:** [PaddleOCR](https://github.com/PaddlePaddle/PaddleOCR) PP-OCRv6 small multilingual recognition model (Apache-2.0), using the official ONNX export.
* **Local LLM:** [java-llama.cpp](https://github.com/bernardladenthin/java-llama.cpp) (`net.ladenthin:llama-android`, MIT) and [llama.cpp](https://github.com/ggml-org/llama.cpp) (MIT) for on-device GGUF inference. Model weights are downloaded from Hugging Face under their respective licenses.
* **Comic Text Detector:** [dmMaze/ComicTextDetector](https://github.com/dmMaze/ComicTextDetector) for the deep learning text detection model.
* **Neural Inpainting:** [AOT-GAN](https://github.com/researchmm/AOT-GAN-for-Inpainting) for background reconstruction.
* **Typography:** *CC Wild Words Roman* comic typeface.

---

## License

This project is licensed under the **GNU General Public License v3.0 (GPLv3)**. See the [LICENSE](../LICENSE) file for full details.
