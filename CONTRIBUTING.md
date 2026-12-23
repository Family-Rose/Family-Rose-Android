# Contributing to Family Rose Android

Thanks for helping improve Family Rose Android!

## Development Workflow

1. Fork the repository and create a feature branch from `main`.
2. Keep changes focused and well-scoped. Avoid mixing unrelated refactors with feature work.
3. Follow standard Kotlin conventions and existing Compose state patterns (state hoisted out of reusable composables where practical, offline-first writes through `SyncRepository`).
4. Never commit secrets, keystores, `local.properties`, or personal tokens.
5. Verify your branch compiles cleanly before opening a pull request:
   ```bash
   ./gradlew assembleDebug
   ```
6. Open a pull request describing what changed, why, and how you tested it (including screenshots for UI changes).

## Issues & Feature Requests

- Use the GitHub issue templates for bugs and feature requests.
- For bugs, include Android version, device brand (especially for OEM background/alarm behavior), and steps to reproduce.

## RTL & Persian Typography

All UI screens should stay clean in Right-to-Left (`LayoutDirection.Rtl`), support both dark and light modes, and use Persian digits via `PersianDateUtil.toFaDigits(...)` where appropriate.
