# Changelog

All notable changes to **ResumeCraft SG** are documented in this file.

## [Unreleased]

### Added
- **AI Cover Letter Generator (Optional)**
  - Separate Room database table (`cover_letters`) with non-destructive `MIGRATION_1_2` so existing resumes remain intact across upgrades and independent of cover letter edits/deletions.
  - Gemini AI generation and refinement via Firebase AI Logic (`AiCoverLetterHelper` + `FirebaseAiResumeService`) enforcing Singapore English (UK spelling), 250–400 word single-page A4 target, anti-fabrication rules, and NRIC/FIN redaction.
  - Editable Cover Letter workspace (`CoverLetterScreen`, `CoverLetterViewModel`, `CoverLetterPreviewCard`) supporting both saved-resume-linked and standalone drafts, with 7 actions: **Regenerate**, **Improve Tone**, **Make Concise**, **Personalise**, **Copy Text**, **Export/Share A4 PDF**, and **Save**.
  - Selectable-text A4 business-letter PDF export (`CoverLetterPdfGenerator`) matching selected resume template typography with automatic paragraph spacing and multi-page overflow handling.
  - **Home** screen shortcut (`Cover Letter Generator`) and optional, dismissible prompt card on **Resume Preview** (never blocking resume export).
  - Unit and Robolectric tests in `CoverLetterUnitTest.kt` covering prompt rules, NRIC redaction, JSON parsing, single/multi-page PDF pagination, Room CRUD & `MIGRATION_1_2`, and ViewModel validation.

## [Previous Milestones]

### Added
- **Import Existing Resume & Tailor with AI**: 6-step PDF/DOCX upload, text extraction with `PdfRenderer` OCR fallback, 10-section parsing, JD match & side-by-side AI tailoring, template conversion, and read-only original file preservation.
- **GitHub CI & Governance**: `.github/workflows/android-ci.yml`, branch protection ruleset template, `CODEOWNERS`, PR template, Dependabot config, `CONTRIBUTING.md`, and `README.md`.
- **ResumeCraft SG Core MVP**: Guided 9-section resume builder, 5 Singapore-friendly A4 templates, native selectable-text PDF generator, 7-dimension ATS checker, Firebase AI Logic resume assistant, Room local persistence, DataStore settings, and QA test suite.
