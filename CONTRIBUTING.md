# Contributing to ResumeCraft SG

## Branching & PR Workflow
1. Create a short-lived branch from `main` (for example: `feat/import-resume`, `fix/pdf-pagination`, `test/ats-parser`).
2. Keep commits focused and avoid committing `.env`, keystores, or personal data.
3. Run tests locally before pushing:
   ```bash
   ./gradlew :app:testDebugUnitTest
   ```
4. Open a Pull Request targeting `main` and complete the PR checklist.
5. Wait for the `build-and-test` GitHub Actions check to pass, address all review comments, and merge via **Squash and merge**.

## One-Time GitHub Setup
After pushing these files to GitHub:
1. Edit `.github/CODEOWNERS` and replace `@YOUR_GITHUB_USERNAME` with your GitHub username or team handle.
2. Go to **Settings → Rules → Rulesets → New ruleset → Import a ruleset** and select `.github/branch-ruleset.main.json`.
   - *(Note: If you work solo without a second reviewer, set **Required approvals** to `0` while keeping the `build-and-test` status check required.)*
3. Trigger one PR or run **Actions → Android CI → Run workflow** so GitHub registers the `build-and-test` check.
