# Policy: desktop shell, WebView and front-end

Smbox is a desktop app. The UI is HTML served by an embedded Spring Boot on `127.0.0.1` and shown in a
JavaFX `WebView` on Linux and Windows.

## Rules

1. **Offline only.** No CDN, web font service or remote script at runtime. Every asset is
   self-hosted under `src/main/resources/static/`. New npm packages are bundled by `buildEditorJs`, and
   their licences go to `THIRD-PARTY-NOTICES.txt`. Fonts and icons under `static/` go there too, through
   `src/main/frontend/scripts/asset-notices.json`.
2. **No native JS dialogs.** The WebView has no handlers for `alert`, `confirm` or `prompt`, so they do
   nothing or block. Use the in-page `role="dialog"` fragment and `static/js/dialog.js`.
3. **Links to the web open in the system browser** through `POST /desktop/open-link` →
   `HostServices`, from `smbox-shell.js`, which prevents the click so the WebView never requests the page
   itself. As a safety net, `NavigationPolicy` cancels any load away from `127.0.0.1` and opens it
   externally.
4. **Tailwind classes must appear in a template.** Tailwind scans `templates/**/*.html` only, so a class
   used only in Java or JS is not generated. After changing classes, run `./gradlew buildTailwindCss`
   and commit the regenerated `static/css/app.css`.
5. **Generated files are not edited by hand:** `static/css/app.css` (from `src/main/tailwind/input.css`),
   `static/js/editor.bundle.js` and `THIRD-PARTY-NOTICES.txt` (from `src/main/frontend/`). Change the
   source and rebuild.
6. **Design tokens:** accent `blue-600` (hover `blue-700`, focus `blue-500`, selection
   `blue-50`/`blue-100`), success (save/publish) `emerald-600`, destructive `red-600`
   outline. `font-sans` = Inter for UI, `font-serif` = Merriweather for titles and content. Templates
   wrap their content in `layout.html`, whose panes scroll on their own; the page itself never does.
7. **Startup invariants:** `SmboxLauncher` must not extend `javafx.application.Application`. JavaFX
   stays on the classpath (no module path or jlink). One instance at a time (`SingleInstance` lock).
8. **Both OSes.** Paths go through `SmboxPaths` (forward slashes in the JDBC URL). Keyboard shortcuts
   use Ctrl on both Linux and Windows. Installers are built on their own OS.
9. **Tests don't start the JavaFX window.** Test the web layer with MockMvc, and the page scripts
   with the frontend tests (`./gradlew testEditorJs`).
10. **Fonts are WOFF or TTF, static, one file per weight.** The WebView rejects WOFF2, draws every weight
    of a variable font as regular, and does not slant a font, so italics need their own files too. Use
    unmodified upstream files (the OFL reserves font names), commit their licence next to them as
    `LICENSE*.txt`, and list them in `asset-notices.json` (then `./gradlew buildEditorJs`). Current
    sources: `@fontsource/inter` 5.3.2, `@fontsource/merriweather` 5.3.1 (latin and latin-ext, listed in
    `static/css/fonts.css`) and `@fortawesome/fontawesome-free` 6.0.0.

## How it is checked

- Claude Code hook `.claude/hooks/protect-generated.sh` blocks hand edits to generated files.
- `NavigationPolicyTest`, `DesktopControllerIT`, `WebViewFontsTest`, `ThirdPartyNoticesTest`, frontend tests.
- Review: look for CDN URLs, native dialogs, Java-only Tailwind classes, hand-edited bundles.
