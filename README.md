# PhotoDoc Pro

Turn a photo of a page into a clean, editable document, entirely on your phone.

**Capture or pick a photo → crop / rotate / enhance → on-device OCR → auto-formatted text you can fix → export PDF, DOCX or TXT → preview, rename, share, delete.**

No accounts, no API keys, no subscriptions. Text recognition runs on the device.

---

## Features

| Area | What it does |
|---|---|
| Capture | **Take Photo** (camera) or **Choose from Gallery** (system photo picker, no storage permission needed) |
| Image prep | Draggable crop frame, rotate left/right, **Original / Grayscale / Enhanced / Black & white** modes, contrast and brightness sliders, "Preview result" shows exactly what OCR will read |
| OCR | **English / Latin** with Google ML Kit (bundled model, works offline immediately). **Tamil + English** with Tesseract (language pack bundled by the CI build, or a one-time in-app download) |
| Auto-format | Detects the **title**, a **date / header** line, **headings**, **paragraphs**, **bullets** and **numbered lists**, repairs hyphenated line breaks and common OCR bullet mistakes |
| Editing | Editable title, date and body, heading / bullet / number toolbar, live **Preview** tab, "Reset to scanned text" |
| Export | **PDF** (paginated, Tamil-capable), **DOCX** (real Word styles and lists), **TXT**. A4 or US Letter. Several formats in one go |
| Documents | History list, built-in preview (PDF viewer with zoom; formatted preview for DOCX/TXT), **open** in another app, **share** sheet, **rename**, **delete**, **save a copy** to Downloads, **edit text** again later |
| States | Loading, empty, permission (granted / denied / blocked in settings) and error dialogs with retry |

### Privacy and permissions
* **Camera** is requested only when you tap *Take Photo*. If you deny it, the app explains why and offers *Open settings*; the gallery still works.
* **Storage / Media: no permission needed.** The gallery uses the Android photo picker, documents live in the app's private storage, and *Save a copy…* uses the system file picker.
* **Internet** is used for exactly one thing: the optional one-time download of the Tamil language pack (only if it was not bundled in the APK).

---

## Get the APK with GitHub Actions (free, no Android Studio needed)

### 1. Create an empty repository
1. Sign in at <https://github.com> and click **New repository**.
2. Name it `PhotoDocPro`, keep it empty (do **not** add a README or .gitignore), click **Create repository**.

### 2. Push this project
Open a terminal in the project folder (the one containing `settings.gradle.kts`) and run:

```bash
git init
git add .
git commit -m "PhotoDoc Pro"
git branch -M main
git remote add origin https://github.com/<your-username>/PhotoDocPro.git
git push -u origin main
```

(Use a personal access token as the password if GitHub asks, or sign in with the GitHub CLI: `gh auth login`.)

> Uploading through the website also works, but make sure the hidden `.github/workflows/build-apk.yml` file is included. Using `git` avoids that problem.

### 3. Let the workflow build it
1. Open the **Actions** tab of your repository. The workflow **Build PhotoDoc Pro APK** starts automatically on every push to `main`.
   You can also start it manually: *Actions → Build PhotoDoc Pro APK → Run workflow*.
2. The first build takes roughly 6-10 minutes (later ones are faster thanks to caching).

### 4. Download the APK
1. When the run shows a green check, open it.
2. Scroll to **Artifacts** and download **PhotoDocPro-apk** (a zip).
3. Unzip it. You get:
   * `PhotoDocPro-debug.apk`: the one to install first
   * `PhotoDocPro-release.apk`: a shrunk (R8) build signed with the debug key unless you add your own keystore (see below)

Artifacts are kept for 30 days. For a permanent public download link, push a version tag:

```bash
git tag v1.0.0
git push origin v1.0.0
```
The workflow then attaches both APKs to a **GitHub Release** on the *Releases* page.

### 5. Install on your phone
1. Copy the APK to the phone (USB, Google Drive, e-mail, or download the artifact directly on the phone).
2. Tap the file. When Android asks, allow **Install unknown apps** for your browser / file manager.
3. Tap **Install**, then open **PhotoDoc Pro**.

---

## Build locally (optional)

Requirements: JDK 17, the Android SDK (easiest: install Android Studio), Gradle 8.9.

```bash
# one-time: create the Gradle wrapper (needs a Gradle install) or just open the folder in Android Studio
gradle wrapper --gradle-version 8.9

# optional: bundle English + Tamil OCR data so Tamil works offline from the first launch
bash scripts/fetch-tessdata.sh

./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

With a connected phone (USB debugging on): `./gradlew installDebug`.

---

## Optional: sign the release APK with your own key

Without this the release APK uses the debug key, which is fine for personal use and lets you update over the debug build. For your own key, create a keystore once:

```bash
keytool -genkeypair -v -keystore release.jks -alias photodoc -keyalg RSA -keysize 2048 -validity 10000
base64 -w0 release.jks > release.jks.b64     # macOS: base64 -i release.jks | tr -d '\n'
```

Then in the GitHub repo go to *Settings → Secrets and variables → Actions* and add:

| Secret | Value |
|---|---|
| `KEYSTORE_BASE64` | contents of `release.jks.b64` |
| `KEYSTORE_PASSWORD` | keystore password |
| `KEY_ALIAS` | `photodoc` (or your alias) |
| `KEY_PASSWORD` | key password |

Keep `release.jks` private and backed up. Never commit it (it is in `.gitignore`).

---

## Project layout

```
PhotoDocPro/
├── .github/workflows/build-apk.yml      CI: builds debug + release APKs, uploads artifact, tags -> Release
├── scripts/fetch-tessdata.sh            downloads eng + tam Tesseract models into app assets (CI runs it)
├── settings.gradle.kts / build.gradle.kts / gradle.properties
└── app/
    ├── build.gradle.kts, proguard-rules.pro
    └── src/main/
        ├── AndroidManifest.xml
        ├── res/ (theme, launcher icon, FileProvider paths)
        └── java/com/photodocpro/app/
            ├── MainActivity.kt, PhotoDocApplication.kt
            ├── ocr/        MlKitEngine, TesseractEngine, TessDataManager, OcrManager, OcrModels
            ├── format/     TextFormatter (OCR -> title/date/headings/paragraphs/bullets), DocMarkup, DocModels
            ├── export/     PdfExporter, DocxExporter, DocumentExporter, ExportOptions
            ├── data/       DocumentRepository (history + files), AppSettings, DataModels
            ├── util/       ImageLoader (EXIF-aware decode), ImageProcessor (rotate/crop/enhance), FileUtils
            ├── viewmodel/  ScanViewModel (scan pipeline), HistoryViewModel
            └── ui/         AppRoot (navigation), theme/, components/ (crop view, PDF preview, dialogs...), screens/
```

## Tips for the best OCR results
* Photograph the page flat, in even light, with the text filling most of the frame.
* Crop tightly around the text, rotate until it is upright, then try **Enhanced**. Use **Black & white** for shadows or low contrast, and check *Preview result*.
* Pick **Tamil + English** for Tamil or mixed Tamil/English pages.
* Always skim the **Review & edit** screen: OCR is good, not perfect.

## Troubleshooting
* **Workflow fails:** open the failed step in the Actions log; the error is printed there. The *Fetch offline OCR language data* and *Build release APK* steps are allowed to fail without stopping the debug APK.
* **"App not installed":** an app with the same id signed by a different key is already installed. Uninstall it first.
* **Tamil asks for a download:** the language pack was not bundled (CI could not fetch it). Allow the one-time download, or run `scripts/fetch-tessdata.sh` before building.
* **No text detected:** crop closer, rotate upright, switch the enhance mode, or choose the right language.

## Tech notes
Kotlin 2.0, Jetpack Compose (Material 3), Navigation Compose, ML Kit Text Recognition 16.0.1 (bundled Latin model), Tesseract4Android 4.9.0, Android `PdfDocument` / `PdfRenderer` for PDF, hand-written Office Open XML for DOCX, org.json for the local history index. minSdk 24, target/compile SDK 35, AGP 8.7.3, Gradle 8.9.

Tesseract language data is © the Tesseract OCR project (Apache 2.0).
