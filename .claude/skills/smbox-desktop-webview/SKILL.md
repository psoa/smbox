---
name: smbox-desktop-webview
description: Smbox desktop/WebView/front-end policy. Use when changing templates, CSS/Tailwind classes, page JavaScript, the TipTap editor, dialogs, links, static assets or npm packages, JavaFX startup (SmboxLauncher/SmboxApplication), window behaviour or packaging.
---

Read and apply `docs/policies/desktop-webview.md`. In short: offline only (no CDN, self-hosted
assets, licences in THIRD-PARTY-NOTICES); never `alert`/`confirm`/`prompt` (use the in-page dialog
fragment and `dialog.js`); external links go through `POST /desktop/open-link`; Tailwind classes must
appear in a template, then `./gradlew buildTailwindCss`; never hand-edit `app.css`,
`editor.bundle.js` or `THIRD-PARTY-NOTICES.txt`; accent blue-600 (hover blue-700, focus blue-500, selection
blue-50/blue-100) / emerald-600 / red-600 outline;
`SmboxLauncher` never extends `Application`; works on Linux and Windows; tests don't start JavaFX.
