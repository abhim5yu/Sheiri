# Sheiri app source notes

This directory currently contains the main application implementation in `MainActivity.kt`.

Before changing it:
- Locate the exact composable/helper and follow its call chain.
- Identify who owns prompt state and how edits/imports/deletes are persisted.
- Keep prompt IDs, titles, text, categories, image URIs, and the existing JSON representation compatible.
- Do not perform a broad file split as part of an unrelated feature.
- If extracting code, move one cohesive responsibility at a time and keep package visibility/imports correct.
- Verify the app compiles after each structural extraction.
