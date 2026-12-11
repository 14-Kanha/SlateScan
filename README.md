<h1 align="center">SlateScan</h1>

<p align="center">
  A minimal, fast, and privacy-first Android document scanner, PDF &amp; Word viewer/editor — built with Jetpack Compose, Material 3, and on-device ML.
</p>

<p align="center">
  <a href="https://github.com/14-Kanha/SlateScan/releases"><img src="https://img.shields.io/github/v/release/14-Kanha/SlateScan?logo=github" alt="Release" /></a>
  <a href="LICENSE"><img alt="License" src="https://img.shields.io/github/license/14-Kanha/SlateScan?color=blue" /></a>
</p>

---

## Features

### Smart Camera & Capture
- **Auto & Manual Capture**: Toggle between `MANUAL` and `AUTO` capture with a live stability progress ring around the shutter button.
- **Hardware Camera Stabilization**: Enables Camera2 Optical Image Stabilization (OIS), Video Stabilization, and continuous autofocus when supported, paired with a gyroscope/accelerometer motion gate (`Hold camera steady…`) and EMA quad smoothing.
- **Flash Modes**: Cycle through **Auto Flash**, **Flash on Scan**, **Continuous Torch**, and **Off**.
- **Blur Detection & Retake**: Laplacian variance blur check flags blurry captures with one-tap **Retake** or **Keep**.
- **3×3 Grid & Tap-to-Focus**: Optional rule-of-thirds viewfinder grid and tap-to-focus reticle.

### Two-Sided (Duplex) Scanning
- Switch to **2-Sided** mode to scan all front sides (`1, 3, 5, 7…`) followed by all back sides (`2, 4, 6, 8…`).
- Automatically interleaves pages into `1, 2, 3, 4, 5, 6, 7, 8…` before preview and export.

### Precision Editing & Cropping
- **Corner & Side-Edge Crop Handles**: Adjust any of the 4 corners or 4 side midpoints with a real-time magnifying loupe, plus one-tap **Auto** crop and **Full** page crop.
- **In-Place Page Rescan**: Rescan any blurry or incorrect page directly from the preview toolbar without disturbing the order of other pages.
- **Filters & Adjustments**: Original, Color, Grayscale, Black & White, Left/Right rotation, single-tap `‹` / `›` page rearrangement, drag-and-drop reordering, Delete page, and Delete all.
- **Auto Crop Everywhere**: One-tap Auto Crop available in the Crop screen, Document preview, and PDF viewer.

### Document Home & Folders
- **Folders & Organization**: Create, rename, and delete folders; scan directly into a selected folder; move, rename, favourite, or share saved PDFs.
- **Search & Filters**: Search across folders and documents, or filter by **All docs**, **Recent**, and **Favourite**.
- **Instant Thumbnails**: Real first-page thumbnail previews stored alongside each document.

### Built-In PDF & Word (`.docx`) Viewers
- **PDF Viewer, Editor & Print**:
  - Powered by Android's `PdfRenderer` with a bounded 6-page LRU bitmap cache for lag-free scrolling on 100–200+ page PDFs.
  - Pinch-to-zoom, inline page editing (Filter, Crop, Auto Crop, Rotate, Delete, Delete All), **Share**, and native Android **Print**.
- **Word (`.docx`) Viewer, Editor & Print View**:
  - Pure-Kotlin `.docx` parser and writer (`ZipInputStream` / `XmlPullParser`).
  - **Read** mode, inline **Edit** mode (Heading, Bold, Italic, add/remove paragraphs, Save back to `.docx`), paginated A4 **Print View**, and native Android **Print**.

### On-Device OCR & Export
- **Offline OCR**: Downloadable Tesseract language packs for searchable PDFs.
- **Export**: Save as PDF or JPEG with configurable quality, filename styles, and default export directory.
- **Themes**: **Minimal Mono** (default), **System**, **Light**, and **Dark** themes with translucent Liquid Glass controls.

---

## Building from Source

### Requirements
- **JDK 21** (`JAVA_HOME` configured)
- **Android SDK** (`compileSdk 37`, `minSdk 26`, `targetSdk 37`)

### Build & Test
```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
```

Generated debug APKs are output to:
`app/build/outputs/apk/debug/`

---

## License

This project is licensed under the **GNU General Public License v3.0** — see [LICENSE](LICENSE) for details.
Derived from [FairScan](https://github.com/pynicolas/FairScan).
