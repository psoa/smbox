# Desktop shell

> Retroactive requirement: describes behaviour as implemented today (verified against the code, not run). Confirmed planned changes from the rich text feature are summarised at the end; see [rich-text-editing.md](rich-text-editing.md).

## Problem / goal

Smbox should feel like a normal desktop program on Linux and Windows: install it, double-click it, get a
window. It should not need a browser, open network ports to other machines, or run twice against the same
data. It should remember where the user left the window.

## User stories

- As a user, I want to install Smbox from a `.deb` (Linux) or `.msi` (Windows) and start it from the menu or a shortcut, so that it behaves like any other desktop app.
- As a user, I want the app to open in its own window, so that I don't need a browser.
- As a user, I want to be told if Smbox is already running when I start it again, so that I don't corrupt my notes by running two copies.
- As a user, I want the window to reopen with the same size, position and maximised state as when I closed it, so that I don't rearrange it every time.
- As a user, I want my notes and app files in one predictable folder in my home directory, so that I can find and back them up.
- As a user, I want the app to make no network calls and be unreachable from other machines, so that my notes stay private.
- As the maintainer, I want to export a runnable jar to a fixed folder, so that I can run the latest build without an installer.

## Acceptance criteria

### Startup and window

- Given the app is launched, then it creates `~/smbox/data/` if missing (`~` is the user's home folder, e.g. `C:\Users\<name>` on Windows).
- Given no other Smbox is running, then the app starts its internal web server on `127.0.0.1` only, on a random free port chosen at each launch, and opens a window titled "Smbox" with the Smbox icon, showing the post list.
- The window appears only once the internal server is ready. There is no splash screen. If the server is not ready within 60 seconds, startup fails.
- Given the user closes the window, then the window state is saved, the internal server shuts down and the process exits.

### Panes (feature [email-layout](../features/email-layout/spec.md))

- Given a page at least 1024 px wide, then a post page shows three panes side by side that fill the window: folders, post list, and the reading pane (post or form). Category pages show the folder pane and one wide pane.
- Given a narrower page, then exactly one pane is shown: the list on `/posts`, and the reading pane on post pages and forms. A top bar holds the Smbox name, "Write" and a "Menu" that opens the folder pane's content, and a post has "Back to posts".
- The folders, the list rows and the reading pane scroll on their own. The page itself never scrolls, and the search box and action bar stay visible.
- Given a page has just loaded, when the user presses a scroll key without clicking first, then the main pane scrolls (the list on `/posts`, otherwise the reading pane).
- The first Tab stop is "Skip to content", which moves to the main pane.

### Single instance

- Given Smbox is already running for this user, when the user starts it again, then an information dialog "Smbox is already running." is shown and the second copy exits after it is dismissed. The running copy is not brought to the front.
- Given Smbox crashed or was killed, when it is started again, then it starts normally. The lock is held by the running process, so a leftover `~/smbox/smbox.lock` file does not block startup.
- Given the lock file cannot be created or opened (e.g. no permission), then startup fails with an error.

### Window preferences

- Given there is no saved window state, then the window opens at 1200 x 800, positioned by the system.
- Given the user closes the window normally, then its maximised flag, position and size are written to `~/smbox/window.properties`.
- Given saved state exists, when the app starts, then the saved width and height are restored, clamped to at least 640 x 480 and at most the primary screen's usable area.
- Given the saved position overlaps the primary screen's usable area, then the window is placed there. Otherwise (e.g. it was on a now-missing monitor) the saved position is ignored.
- Given the window was maximised when closed, then it opens maximised.
- Given the preferences file is missing, unreadable or has bad values, then defaults are used and the app still starts.

### Data locations

All app files live under `~/smbox/`:

| File | Purpose |
|---|---|
| `~/smbox/data/smbox.db` | SQLite database with all posts and categories |
| `~/smbox/smbox.lock` | Single-instance lock |
| `~/smbox/window.properties` | Window size, position and maximised state |
| `~/smbox/smbox.log` | Application log (Spring Boot default rotation) |

### Privacy

- The app makes no network calls at runtime. Fonts, icons and styles are bundled with the app.
- The internal server listens only on `127.0.0.1` and cannot be reached from other machines.

### Packaging (maintainer)

- `jpackageLinux` produces a `.deb` (app name "Smbox", desktop shortcut, menu group "Office", vendor "psoa"). It must be run on Linux.
- `jpackageWindows` produces an `.msi` with a Start-menu entry, a desktop shortcut and a choice of install folder. It must be run on Windows.
- Both installers bundle the Java runtime used for the build. The user does not need Java installed.
- `exportJar` copies the runnable jar to `~/app/smbox/smbox.jar`, or to `-PexportDir=<path>`.
- The installed app version is 0.0.1 (from the project version, without `-SNAPSHOT`).

## Out of scope

- macOS packaging (not supported, although a macOS JavaFX variant can be selected at build time).
- Auto-update.
- Multiple user profiles or choosing a different data folder.
- System tray, global shortcuts.
- Opening the app in an external browser.

## Known issues / gaps

- **Maximised windows lose their normal size.** When the window is maximised at close, the maximised size and position are saved (a code comment claims otherwise). After restarting and un-maximising, the window stays screen-sized.
- Window state is saved only on a normal window close, not after a crash or a forced kill.
- Position restoring only considers the primary screen. A window last used on a secondary monitor reopens at the default position.
- The second-launch dialog is English only and does not focus the running window.
- The built jar contains JavaFX for the build machine's OS only, so a jar built on Linux will not run on Windows and vice versa.
- The first build downloads the Tailwind CLI from GitHub, so it needs network access. This is a build-time exception to "no network".
- Startup failures (e.g. database errors) leave no on-screen message, only the log.
- The internal server has no authentication. Any local process (or a web page that guesses the port) can call it, including the REST API and the GET-based delete links.
- No JavaScript dialog handlers (`confirm`/`alert`/`prompt`) are registered on the WebView, so pages must not use them. Confirmations, including Delete, use the in-page dialog (`dialog.js`).
- **Icons and app fonts may not load in the desktop window (cause not proven).** Seen on the Linux development machine with JavaFX 25.0.4 in December 2026: the WebView reported a load error for the bundled Font Awesome files and never loaded Inter or Merriweather. Some icons came from a Font Awesome installed on the system, others showed as boxes or wrong characters (the logo, several editor toolbar buttons), and text used a system serif font. Only `.woff2` font files are bundled, so a missing WOFF2 decoder in the WebView is likely, but untested. Windows and other Linux machines have not been checked.
- Clicking an external link today would navigate the app window itself away from Smbox, with no back button.
- The WebView keeps cookies in memory only, so the language choice probably resets on restart (see [internationalization.md](internationalization.md)).

## Planned changes from rich text editing (confirmed)

See [rich-text-editing.md](rich-text-editing.md). Desktop-level requirements it adds:

- **External links open in the system's default browser** (or mail program for `mailto:`) on Linux and Windows, from the post view and from the editor (Ctrl+click or the link's "open" action). The Smbox window never navigates to an external page. Only http(s) and mailto links are allowed.
- **No native JS dialogs.** New warnings (e.g. switching language with unsaved changes) are in-page dialogs, because the WebView's `confirm()`/`alert()`/`prompt()` are not wired up.
- **New data files:** personal spell-check word lists, one per language (English and pt-BR), stored under `~/smbox/` through the single source of file locations. They survive restarts and upgrades and are never deleted by the app. They are added to the data locations table once their names are decided.
- **Language persistence:** the chosen language must survive restarts, because spell checking depends on it.
- **Bundled assets:** the editor and the English and pt-BR dictionaries ship inside both installers. There are no runtime downloads.

## Open questions

- Should the second launch bring the existing window to the front instead of showing a dialog?
- Should the data folder be configurable (e.g. for syncing via a cloud folder)?
