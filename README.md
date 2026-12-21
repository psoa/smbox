# Smbox

**English** | [Português (Brasil)](README.pt-BR.md)

Smbox is a small, simple desktop app for writing down thoughts that are not meant to be made public.
Think of free-writing brainstorms, like the ones sometimes suggested during therapy or other
treatment: it works more like a personal diary than a notes or publishing tool. There is no sharing,
no account and no cloud; what you write stays on your computer.

You write dated posts with rich text, sort them into categories and search them, in a three-pane
window: categories on the left, the post list in the middle and the open post on the right. It runs on
Linux and Windows, in English or Brazilian Portuguese, and works fully offline: your posts stay in a
SQLite file in your home folder.

![Smbox with the post list and an open post](docs/images/smbox.png)

## Features

- Posts with a date, a title and rich text: headings, bold, italic, lists, checklists, quotes, code,
  tables and links. Content is stored as Markdown.
- Categories, shown as folders. A post can be in several categories.
- Search by title, content or date (`YYYY-MM-DD`).
- Links in posts open in your normal web browser.
- English and Brazilian Portuguese, switched from the window itself.
- No account, server or internet connection needed to use it.

## Requirements

| To | You need |
|---|---|
| Build | **JDK 25** (for example Eclipse Temurin 25), with `java` and `jpackage` on the `PATH`. Gradle comes with the project (`./gradlew`). |
| First build | Internet access. Gradle downloads the Java libraries, Node.js and the npm packages for the editor, and the Tailwind CSS command-line tool. Later builds and the app itself work offline. |
| Linux installer | A Debian-based system (Debian, Ubuntu, Mint...) with `dpkg-deb` and `fakeroot`. |
| Windows installer | Windows, with the [WiX Toolset](https://wixtoolset.org/) on the `PATH`, which `jpackage` uses to build `.msi` files. |

The installers include their own Java runtime, so the computer where you install Smbox does not need
Java.

## Build and install on Linux (.deb)

```bash
git clone https://github.com/psoa/smbox.git
cd smbox
./gradlew jpackageLinux
```

The installer is written to `build/jpackage/smbox_<version>_amd64.deb`. Install it with:

```bash
sudo apt install ./build/jpackage/smbox_0.1.0_amd64.deb
```

Smbox then appears in the applications menu (group "Office"). It is installed under `/opt/smbox`.

To update, build and install the newer `.deb` the same way. To uninstall, run `sudo apt remove smbox`.
Neither touches your notes.

## Build and install on Windows (.msi)

`jpackage` cannot build a Windows installer on Linux, so run this on Windows:

```bat
git clone https://github.com/psoa/smbox.git
cd smbox
gradlew.bat jpackageWindows
```

Run the `.msi` from `build\jpackage\`. It adds Smbox to the Start menu and the desktop, and lets you
choose the installation folder.

> The Windows installer has not been tested for the current version yet.

## Run without installing

With JDK 25 you can also build the app as a single jar and run it directly:

```bash
./gradlew bootJar
java -jar build/libs/smbox-0.1.0-SNAPSHOT.jar
```

The jar contains JavaFX for the operating system it was built on, so build it on the same kind of
system where you run it. `./gradlew exportJar` copies it to `~/app/smbox/smbox.jar` (choose another
folder with `-PexportDir=<path>`).

## Your data

On first launch Smbox creates a `smbox` folder in your home folder (`%USERPROFILE%\smbox` on Windows):

| Path | Purpose |
|---|---|
| `smbox/data/smbox.db` | Your notes (SQLite database) |
| `smbox/settings.properties` | Chosen language |
| `smbox/window.properties` | Window size and position |
| `smbox/smbox.log` | Application log |
| `smbox/smbox.lock` | Makes sure only one Smbox runs at a time |

To back up your notes, close Smbox and copy `smbox/data/smbox.db`. Installing, updating or removing
Smbox never changes this folder.

If Smbox is already open, starting it again shows "Smbox is already running" instead of a second
window.

## Development

```bash
./gradlew bootRun          # open the app with hot reload
./gradlew test             # Java tests
scripts/verify.sh          # everything CI runs: message files, Java and editor tests
```

Careful: `bootRun` uses your real `~/smbox` folder, so it opens your own notes.

Smbox is a Spring Boot 3.5 application with Thymeleaf pages and SQLite, shown in a JavaFX WebView.
The editor is built on TipTap. [AGENTS.md](AGENTS.md) describes the code and the rules for changing it,
[docs/process/README.md](docs/process/README.md) the way changes are planned and reviewed, and
[docs/requirements/](docs/requirements/README.md) what the app does today.

## License

Copyright (C) 2020-2026 psoa

Smbox is free software: you can use it, study it, change it and share it, including changed versions,
under the terms of the [GNU General Public License, version 3](LICENSE) (GPL-3.0) or, at your option,
any later version. If you distribute Smbox or a changed version, you must do so under the same
licence and make its source code available.

**Smbox is provided "as is", without any warranty.** The author is not responsible for how it is used,
nor for any loss or damage that results from using it, including the loss of notes. Use it at your
own risk and keep backups. See sections 15 and 16 of the [licence](LICENSE).

## Third-party software

Smbox bundles third-party libraries, fonts (Inter, Merriweather) and icons (Font Awesome Free). They
are listed, with their licences, in
[THIRD-PARTY-NOTICES.txt](src/main/resources/THIRD-PARTY-NOTICES.txt). They keep their own licences.
