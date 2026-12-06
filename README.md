# PDF Chapter Combiner

A small desktop app that combines several PDF files into one. Each file becomes a
**chapter**: the combined PDF gets a top-level bookmark for every file, pointing to its
first page, and any bookmarks the file already had are kept, nested under its chapter.

![The PDF Chapter Combiner window](docs/screenshot.png)

## Download

- **Mac:** open the disk image and drag the app to Applications. Nothing else to install: it
  carries its own Java.
  - Apple Silicon (M1 and later):
    [PDF-Chapter-Combiner.dmg](https://github.com/PaulCarrick/pdf-chapter-combiner/releases/latest/download/PDF-Chapter-Combiner.dmg)
  - Intel:
    [PDF-Chapter-Combiner-Intel.dmg](https://github.com/PaulCarrick/pdf-chapter-combiner/releases/latest/download/PDF-Chapter-Combiner-Intel.dmg)

  The first time, macOS refuses to open it (it is not signed with an Apple developer
  certificate): open System Settings, Privacy & Security, and click **Open Anyway**.
- **Windows:**
  [PDF-Chapter-Combiner-Windows.zip](https://github.com/PaulCarrick/pdf-chapter-combiner/releases/latest/download/PDF-Chapter-Combiner-Windows.zip).
  Unzip it anywhere (for example into your Documents folder) and run
  `PDF Chapter Combiner.exe` in the folder. It carries its own Java. Windows may warn that it
  comes from an unknown publisher (it is not signed): choose **More info**, then **Run anyway**.
- **Linux:** each carries its own Java. Pick x86_64 for most PCs and servers, ARM (aarch64) for
  ARM machines such as AWS Graviton and Raspberry Pi.
  - Debian, Ubuntu and their relatives:
    [x86_64 (amd64)](https://github.com/PaulCarrick/pdf-chapter-combiner/releases/latest/download/pdf-chapter-combiner_amd64.deb),
    [ARM (arm64)](https://github.com/PaulCarrick/pdf-chapter-combiner/releases/latest/download/pdf-chapter-combiner_arm64.deb).
    Install with `sudo apt install ./pdf-chapter-combiner_amd64.deb`.
  - Fedora, RHEL, AlmaLinux, Rocky and Amazon Linux:
    [x86_64](https://github.com/PaulCarrick/pdf-chapter-combiner/releases/latest/download/pdf-chapter-combiner.x86_64.rpm),
    [ARM (aarch64)](https://github.com/PaulCarrick/pdf-chapter-combiner/releases/latest/download/pdf-chapter-combiner.aarch64.rpm).
    Install with `sudo dnf install ./pdf-chapter-combiner.x86_64.rpm`.
  - Any other Linux (openSUSE, Arch ...), with no install:
    [x86_64](https://github.com/PaulCarrick/pdf-chapter-combiner/releases/latest/download/PDF-Chapter-Combiner-Linux-x86_64.tar.gz),
    [ARM](https://github.com/PaulCarrick/pdf-chapter-combiner/releases/latest/download/PDF-Chapter-Combiner-Linux-aarch64.tar.gz).
    Unpack it anywhere and run `"PDF Chapter Combiner/bin/PDF Chapter Combiner"`.
  - Alpine Linux:
    [x86_64](https://github.com/PaulCarrick/pdf-chapter-combiner/releases/latest/download/PDF-Chapter-Combiner-Alpine-x86_64.tar.gz),
    [ARM](https://github.com/PaulCarrick/pdf-chapter-combiner/releases/latest/download/PDF-Chapter-Combiner-Alpine-aarch64.tar.gz).
    First `apk add fontconfig ttf-dejavu libx11 libxext libxi libxrender libxtst alsa-lib freetype
    giflib libjpeg-turbo lcms2 libpng`, then unpack it and run it as above.

  The packages install into `/opt/pdf-chapter-combiner`, with an entry in the applications menu
  (under Office). To make scanned pages searchable on Linux, also install Tesseract
  (`sudo apt install tesseract-ocr`, `sudo dnf install tesseract`, `apk add tesseract-ocr
  tesseract-ocr-data-eng`).
- **Any computer with Java 17 or newer** (on Windows, Macs and Linux the apps above are easier):
  [pdf-chapter-combiner.jar](https://github.com/PaulCarrick/pdf-chapter-combiner/releases/latest/download/pdf-chapter-combiner.jar).
  Run it with `java -jar pdf-chapter-combiner.jar`. On Windows it reads scanned pages with Windows'
  own text recognition; elsewhere, install Tesseract for that (see below).

Other versions and release notes: [Releases](https://github.com/PaulCarrick/pdf-chapter-combiner/releases).

## What it does

- **Add files…** opens a file chooser where you can pick several PDF or zip files at once.
  You can also drag them from the Finder (or Explorer) onto the list.
- A **zip file** is unpacked (into a temporary folder that is deleted when the app closes):
  - a PDF at the top of the zip is used as if you had added it yourself;
  - a folder at the top of the zip becomes one chapter, titled from the folder's name. When it
    holds several PDFs, each gets a bookmark of its own under the chapter, titled from its file
    name, in the order of their names. PDFs in folders below it go into the same chapter.
  - Files that are not PDFs, and the hidden files a Mac adds to zips, are left out.
- Put the chapters in order by dragging rows, or with **Move up** and **Move down**.
  **Remove** (or the Delete key) takes a file out of the list.
- Each chapter's title starts as its file name, tidied: the `.pdf` is dropped, underscores
  and hyphens become spaces, and a leading number that only orders the files is removed
  (`01_Introduction.pdf` becomes "Introduction", `2) Second steps.pdf` becomes "Second steps").
  A plain number followed by a space is kept, so `2 Corinthians.pdf` stays "2 Corinthians".
  To change a title, click the pencil at the right of its row, press **Rename** (or Enter or F2),
  or double-click it.
- **Help** (at the top right, or F1; on a Mac also Help in the menu bar, Command-?) explains
  everything in the app. Its text is `src/main/resources/.../help.html`.
- **Combine and save…** asks where to save the result and writes one PDF. It opens with the
  bookmarks panel showing; the bookmarks each file already had start folded under its chapter
  (or under its own bookmark, for a chapter made from a zip folder).

**Make scanned pages searchable** (ticked to start): a page that is only a picture, such as a
scanned page, is read for its words, which are written onto the page as invisible text in the
places they appear. The page looks exactly as before, but its words can be searched, selected and
copied in any PDF reader. Pages that already have text are left alone. The text is read with:

- **Apple Vision** on a Mac: the text recognition built into macOS, free, accurate, and nothing to
  install. The app uses it through a small helper, `vision-ocr` (`src/main/swift/VisionOcr.swift`),
  built by `packaging/build-vision-helper.sh` and included in the Mac app.
- **Windows' own text recognition** on Windows 10 and 11 (`Windows.Media.Ocr`): also free and
  built in. The app reaches it through a small PowerShell script, `windows-ocr.ps1` (in
  `src/main/resources`), which it runs with the Windows PowerShell every Windows has. It reads the
  languages installed in Windows (Settings, Time and language, Language). Windows reads only
  upright text, so a page that gives little text is read again turned each way.
- **[Tesseract](https://github.com/tesseract-ocr/tesseract)** elsewhere, such as Linux (free, open
  source), if it is installed (`brew install tesseract`, `apt install tesseract-ocr`).

The invisible text uses the DejaVu Sans font (free; its license is beside it in
`src/main/resources`). A letter it lacks is written as its base letter (Ἐ as Ε), so the word can
still be found.

Files protected only against printing or copying (an "owner password") are combined, and the
combined file is saved without those limits. Files that need a password to open cannot be used.

## Requirements

- Java 17 or newer
- Maven 3.6.3 or newer (only to build it)

## Build

```bash
mvn package
```

This runs the tests and makes `target/pdf-chapter-combiner.jar`, a single jar with everything
it needs. On a Mac, also run `packaging/build-vision-helper.sh` (it needs Xcode's command line
tools) so the jar can read scanned pages with Apple Vision.

## Run

```bash
java -jar target/pdf-chapter-combiner.jar
```

On macOS and Windows you can usually also double-click the jar.

## Make a Mac app

```bash
packaging/build-mac-app.sh          # target/dist/PDF Chapter Combiner.app
packaging/build-mac-app.sh --dmg    # and a disk image to share
```

The app carries its own small Java runtime (about 75 MB), so it runs on Macs without Java.
Drag it into Applications to install it. It needs a JDK 17 or newer to build (for `jpackage`).
The app is built for the processor of the JDK that builds it: use an Apple Silicon (arm64) JDK
for Apple Silicon Macs (for example Homebrew's, `brew install openjdk`, then
`export JAVA_HOME="$(brew --prefix openjdk)/libexec/openjdk.jdk/Contents/Home"`), or an Intel
(x86_64) JDK for Intel Macs. `java -XshowSettings:properties -version 2>&1 | grep os.arch` says which.
The Intel disk image is named `PDF-Chapter-Combiner-Intel.dmg`. Either app reads scanned pages
with Apple Vision: the `vision-ocr` helper is built for both kinds of Mac.

On Linux, `packaging/build-linux-app.sh` makes the `.tar.gz`, `.deb` and `.rpm` for its own processor,
and `packaging/build-linux-in-container.sh` runs it in the right container for each (Debian 12 for the
`.deb` and `.tar.gz`, AlmaLinux 9 for the `.rpm`, Alpine for the Alpine build), so the packages ask for
libraries by the names those systems use. GitHub Actions (`.github/workflows/linux.yml`) builds them for
x86_64 and ARM, installs and starts each one on Debian, Ubuntu, Amazon Linux, Fedora, AlmaLinux and
Alpine (`packaging/test-linux-package.sh`), and only then attaches them to the release.

On Windows, `packaging/build-windows-app.sh` (in Git Bash) makes the Windows app and
`target/dist/PDF-Chapter-Combiner-Windows.zip`. jpackage builds only for the system it runs on,
so the releases' Windows zip is built by GitHub Actions (`.github/workflows/windows.yml`) when a
release is published, or by hand from the Actions tab.

The app is signed only "ad hoc", for the Mac it was built on. Another Mac that gets it by
download will refuse it the first time: open System Settings, Privacy & Security, and click
Open Anyway beside the message about PDF Chapter Combiner (on macOS 14 and earlier,
Control-click the app and choose Open instead). Getting rid of that step needs an Apple Developer ID and notarization.

## How it works

The window uses [FlatLaf](https://www.formdev.com/flatlaf/) (Apache 2.0) with the
[Inter](https://rsms.me/inter/) font (SIL Open Font License) for a clean, modern look: a card
holding the chapters as rounded rows, a soft drop shadow, and one accent colour. On macOS it uses
the Mac's own Open and Save panels.

The PDF work is done with [Apache PDFBox](https://pdfbox.apache.org/) 3. For each file, the
app replaces its bookmarks with a single chapter bookmark that holds the old ones, then
appends the file to the combined document with PDFBox's `PDFMergerUtility`, which copies the
pages and the bookmarks together. See
`src/main/java/io/github/paulcarrick/pdfchaptercombiner/PdfChapterCombiner.java`.

## Tests

```bash
mvn test
```

The tests check the titles made from file and folder names, the reordering of the list, the
unpacking of zip files (including one that tries to write outside its folder), and real merges:
they make small PDFs and zips, combine them, and check the pages, the chapter and part bookmarks
and where each points.

## License

MIT; see [LICENSE](LICENSE).
