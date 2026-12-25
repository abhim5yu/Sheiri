# Sheiri

A local-first Android prompt library.

## Included in this starter
- Compose-based Android app shell
- Prompt creation, listing, search and one-tap copy (starter in-memory implementation)
- Settings screen with GitHub Releases update checker
- GitHub Actions debug build and release workflows

## Build
`gradle assembleDebug`

## Publish an update
Publish a GitHub Release with a tag such as `v1.0.1` and attach an APK. The in-app checker compares the release tag with the installed app version and opens the APK download when a newer version is found.

**Signing:** this starter workflow builds a debug APK for initial testing. For reliable in-place updates that preserve app data, production APKs must all be signed with the same persistent release keystore. Configure that keystore in GitHub Actions before distributing production updates.