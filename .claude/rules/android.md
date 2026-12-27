# Android and Compose rules

Apply to Kotlin and Android source under `app/src/**`.

- Follow the existing Compose/Material 3 patterns and the UI, UX, animation, color, accessibility, and contrast standards in `.claude/rules/ui-ux.md`.
- Keep composables focused; hoist state only when multiple UI elements need to share it.
- Use stable keys for lazy lists and preserve scroll behavior.
- Keep UI work on the main thread; move network and file I/O to an appropriate dispatcher.
- Handle empty, loading, error, and success states for asynchronous work.
- Preserve accessibility labels, usable touch targets, keyboard/controller navigation where applicable, and system light/dark theme behavior.
- Avoid introducing a second source of truth for prompts.
- Preserve the existing local data format and support older saved data when adding fields.
- Do not log prompt contents or other user data.
- Run `gradle :app:assembleDebug` after meaningful source changes when the environment permits.
