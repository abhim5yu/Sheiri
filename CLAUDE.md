# Sheiri development guide

Sheiri is a local-first Android prompt library. Preserve its existing UI, behavior, package ID, data format, and signing identity unless a task explicitly requires a change.

## Before editing
1. Read this file and only the relevant scoped rules.
2. Inspect the exact screen, state owner, persistence path, and related workflow before changing anything.
3. Keep the task narrow. Prefer the smallest correct change; do not rewrite working code or add dependencies for convenience.
4. For UI work, inspect the existing Compose components and preserve the current visual language.
5. Apply `.claude/rules/ui-ux.md` to every UI, animation, UX, or color change and review.

## Project map
- `app/src/main/java/com/sheiri/app/MainActivity.kt`: current Compose app, screens, prompt model, local JSON persistence, import/export, and release update checker.
- `app/build.gradle.kts`: Android configuration, application ID, version defaults, and release signing configuration.
- `.github/workflows/android.yml`: debug build validation.
- `.github/workflows/release.yml`: signed APK release pipeline.

The app currently has a concentrated Kotlin source file. Do not split it mechanically. Extract a component only when its boundaries and dependencies are understood, preserve behavior, and compile after each extraction.

## Non-negotiable constraints
- Keep `applicationId = "com.sheiri.app"`; never add debug/pr suffixes.
- Never generate, replace, or commit a signing key. Production updates must use the existing release keystore supplied through repository secrets.
- Never change prompt persistence keys or JSON fields without a backward-compatible migration.
- Do not remove, rename, or silently change existing features.
- Do not commit secrets, keystores, tokens, local machine files, or generated build output.
- Do not create a pull request for routine repository work when direct changes to `main` are requested.
- Do not claim a build or test passed unless its result was observed.

## Efficient implementation
- Search for the owner of a behavior before editing. Read the smallest relevant set of files.
- Prefer existing helpers and dependencies. Avoid duplicate state, speculative abstractions, and unnecessary comments.
- Make focused changes and inspect the final diff.
- Run the relevant Gradle build/tests. If execution is unavailable, leave verification to the repository Actions workflow and report that honestly.
- For UI changes, check light/dark mode, empty/populated states, scrolling, and large text where relevant.

## Delegation
Use the scoped agents in `.claude/agents/` for independent planning, implementation, and small isolated tasks. The main agent owns integration, conflict resolution, final diff review, and verification. Do not delegate overlapping edits to the same file.
