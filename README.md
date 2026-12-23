# ResumeCraft SG

**ResumeCraft SG** is a native Android resume and CV builder crafted specifically for job seekers applying in Singapore. It combines ATS-friendly A4 templates, local privacy-first storage, selectable-text PDF export, and factual Gemini AI assistance via Firebase AI Logic — with zero hardcoded API keys.

---

## Key Features

### Resume Builder & Version Management
- Guided 9-section editor covering **Personal Information**, **Professional Summary**, **Work Experience**, **Education**, **Skills** (technical, soft, industry), **Certifications**, **Projects**, **Languages**, and **Additional Information**.
- Add, edit, delete, reorder entries, and **rearrange or hide sections** — synced automatically between live preview and exported PDF.
- Local-first persistence with **Room** (`resumecraft_sg.db`) and **DataStore** preferences (theme mode, default template, date format).
- Built-in JSON backup export/import and **multiple resume versions** so you can maintain one master resume and tailor separate copies per role.

### 5 Singapore-Friendly A4 Templates
All templates use single-column ATS-parseable layouts, standard typography, Singapore English headings, selectable vector PDF text, one-page and multi-page support, optional photo (off by default), and omit NRIC/FIN, date of birth, and marital status:
1. **IT & Technology** (`MODERN_PROFESSIONAL`) — skills and delivery impact upfront.
2. **Finance & Banking** (`CORPORATE_CLASSIC`) — classic serif executive styling.
3. **Admin & Operations** (`MINIMALIST_ATS`) — pure zero-graphic ATS clarity.
4. **Engineering & Technical** (`EXPERIENCED_PROFESSIONAL`) — licences, specs, and project execution.
5. **Fresh Graduate** (`FRESH_GRADUATE`) — education, capstone projects, and internships first.

Switching templates never loses any resume data.

### Import Existing Resume & Tailor with AI
A 6-step workflow to bring in an existing **PDF** or **DOCX** resume and adapt it to target roles from JobStreet, LinkedIn, or MyCareersFuture:
1. **Upload** — drag-and-drop (on supported devices/tablets) or device picker with format, corruption, and 10 MB size checks.
2. **Extract & Analyse** — deterministic PDF/DOCX text extraction, plus built-in `PdfRenderer` + Gemini Vision OCR fallback for scanned/image-only PDFs.
3. **Review** — structured mapping into all 10 sections with flagged uncertain/missing fields for manual confirmation (and an offline parser fallback when AI is unavailable).
4. **Tailor with AI** — match score ring, matched/missing keyword chips, requirements & responsibilities highlights, emphasis recommendations, and side-by-side **Original vs Improved** Accept/Reject/Edit cards.
5. **Choose Template** — live A4 conversion across all 5 templates.
6. **Preview, Compare & Export** — compare against the read-only original reference, save a separate editable/tailored copy, and export or share a new A4 PDF.

> **Original File Protection:** Uploaded files are preserved untouched as read-only reference copies in app storage (`files/imports/`), and tailored versions are saved separately.

### Gemini AI Resume Assistant
Powered by **Firebase AI Logic** (`Firebase.ai` + App Check):
- Professional Summary generation from your supplied experience and skills.
- Work experience rewrites using the **STAR method**.
- Responsibility-to-achievement bullet upgrades (asks follow-up questions instead of fabricating metrics).
- Relevant technical & soft skill suggestions.
- Grammar polish in professional **Singapore English** (e.g. *organised, analysed, optimised, programme*).
- Truthful job-description wording alignment.

### Comprehensive ATS Resume Checker
Analyse either a saved resume or an uploaded PDF/DOCX/TXT/JSON file against a pasted job description across **7 dimensions**: Keyword Relevance, Skills Matching, Job Title Relevance, Qualifications Matching, Experience Relevance, Resume Structure, and ATS Parsing Compatibility — with keyword lists, sections needing attention, JD-linked recommendations, and anti-keyword-stuffing reminders.

### AI Cover Letter Generator (Optional)
Create tailored, factual Singapore cover letters linked to any saved resume — or completely standalone:
- Required role details (**Target Job Title**, **Company Name**, **Job Description**) plus optional company info, hiring manager name, and additional highlights.
- Powered by **Firebase AI Logic** with strict anti-fabrication rules, Singapore English (UK spelling), NRIC/FIN redaction, and a concise 250–400 word single-page A4 target.
- Editable draft with 7 actions: **Regenerate**, **Improve Tone**, **Make Concise**, **Personalise**, **Copy Text**, **Export/Share A4 PDF**, and **Save** (stored independently in Room `cover_letters`, preserving all resumes untouched).
- Selectable-text A4 business-letter PDF matching the linked resume template's typography, plus live A4 preview and multi-page overflow handling.
- Accessible from the **Home** screen shortcut and an optional, dismissible prompt on **Resume Preview** (never blocking resume export).

---

## Privacy & AI Integrity
- **Zero client-side API keys** — Gemini runs through Firebase AI Logic with App Check.
- **On-device storage** — resumes stay locally on the user's device with no mandatory account login.
- **PII minimisation** — Singapore NRIC/FIN patterns are automatically redacted before cloud AI requests.
- **No fabrication** — AI prompts explicitly prohibit inventing employers, dates, qualifications, achievements, or numerical metrics, and never guarantee ATS acceptance or interviews.

---

## Tech Stack & Architecture
- **Language & UI:** Kotlin, Jetpack Compose, Material 3 (light & dark themes, adaptive compact/tablet layouts)
- **Architecture:** MVVM with `ViewModel`, `StateFlow`, Coroutines & Flow, manual DI (`ResumeAppContainer`)
- **Storage:** Room v2 (JSON-backed `resumes` + independent `cover_letters` with explicit non-destructive `MIGRATION_1_2`) & Preferences DataStore
- **Navigation:** AndroidX Navigation Compose
- **PDF & Files:** Native `android.graphics.pdf.PdfDocument` vector text generation, `PdfRenderer` for scanned-PDF page rendering, `FileProvider` sharing, zero-permission SAF (`OpenDocument` / `CreateDocument`)
- **AI:** Firebase AI Logic (`firebase-ai`) with App Check
- **Testing:** JUnit 4, Robolectric 4.16.1 (`@Config(sdk = [36])`, native graphics mode for Skia text metrics)

### Project Structure
```text
app/src/main/java/com/example/
├── ai/          # Firebase AI Logic service, schemas, OCR, cover letter helper & NRIC redaction
├── app/         # Dependency container (ResumeAppContainer)
├── data/        # Room DB (v2), DAOs, Moshi JSON codec, DataStore, models & repositories
├── domain/      # Validation, date formatting, TemplateSpec, ATS analyser, file/section parsers
├── pdf/         # Native selectable-text A4 resume & cover letter PDF generators
└── ui/          # Navigation, theme, shared components & feature screens
    └── screens/ # home, resumes, templates, editor, preview, ats, assistant, importer, coverletter, settings
```

---

## Getting Started

### Prerequisites
- Android Studio (compatible with AGP `9.1.1` & JDK 21)
- Android SDK (`minSdk 24`, `compileSdk / targetSdk 37`)
- *(Optional for cloud AI features)* A Firebase project with **Firebase AI Logic** and **App Check** enabled, connected via `app/google-services.json`. All local resume editing, templates, offline parsing, local ATS checks, and PDF export work without Firebase.

### Build & Run Tests
```bash
# Run all unit and Robolectric tests
./gradlew :app:testDebugUnitTest

# Build debug APK
./gradlew :app:assembleDebug
```

> Note: `debug.keystore` and `.env` are gitignored. Never commit API keys, signing passwords, or keystores.

---

## CI & Contribution Workflow
This repository includes GitHub Actions CI and governance templates:
- `.github/workflows/android-ci.yml` — runs unit/Robolectric tests and assembles the debug APK on PRs and pushes to `main`.
- `.github/branch-ruleset.main.json` — ready-to-import branch protection ruleset requiring PRs, reviews, resolved threads, squash merges, and passing `build-and-test` checks.
- `.github/CODEOWNERS`, `.github/pull_request_template.md`, `.github/dependabot.yml`, and [`CONTRIBUTING.md`](CONTRIBUTING.md).
