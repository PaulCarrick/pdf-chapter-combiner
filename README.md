# PDF Chapter Combiner

A small desktop app that combines several PDF files into one. Each file becomes a
**chapter**: the combined PDF gets a top-level bookmark for every file, pointing to its
first page, and any bookmarks the file already had are kept, nested under its chapter.

![The PDF Chapter Combiner window](docs/screenshot.png)

## What it does

- **Add PDFs…** opens a file chooser where you can pick several files at once. You can also
  drag PDF files from the Finder (or Explorer) onto the list.
- Put the chapters in order by dragging rows, or with **Move up** and **Move down**.
  **Remove** (or the Delete key) takes a file out of the list.
- Each chapter's title starts as its file name, tidied: the `.pdf` is dropped, underscores
  and hyphens become spaces, and a leading number that only orders the files is removed
  (`01_Introduction.pdf` becomes "Introduction", `2) Second steps.pdf` becomes "Second steps").
  A plain number followed by a space is kept, so `2 Corinthians.pdf` stays "2 Corinthians".
  Double-click a title to change it.
- **Combine and save…** asks where to save the result and writes one PDF. It opens with the
  bookmarks panel showing; each chapter's own bookmarks start folded under it.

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
it needs.

## Run

```bash
java -jar target/pdf-chapter-combiner.jar
```

On macOS and Windows you can usually also double-click the jar.

## How it works

The PDF work is done with [Apache PDFBox](https://pdfbox.apache.org/) 3. For each file, the
app replaces its bookmarks with a single chapter bookmark that holds the old ones, then
appends the file to the combined document with PDFBox's `PDFMergerUtility`, which copies the
pages and the bookmarks together. See
`src/main/java/io/github/paulcarrick/pdfchaptercombiner/PdfChapterCombiner.java`.

## Tests

```bash
mvn test
```

The tests check the titles made from file names, the reordering of the list, and a real
merge: they make small PDFs (one with bookmarks of its own), combine them, and check the
pages, the chapter bookmarks and where each points.

## License

MIT; see [LICENSE](LICENSE).
