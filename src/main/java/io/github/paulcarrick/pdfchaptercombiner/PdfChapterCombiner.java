package io.github.paulcarrick.pdfchaptercombiner;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSBase;
import org.apache.pdfbox.cos.COSDictionary;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.io.IOUtils;
import org.apache.pdfbox.multipdf.PDFMergerUtility;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentCatalog;
import org.apache.pdfbox.pdmodel.PageMode;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageFitDestination;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDDocumentOutline;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem;

/**
 * Combines PDF files into one. Each chapter gets a top-level bookmark pointing to its first page.
 * A chapter of one file has that file's own bookmarks nested under it; a chapter of several files
 * has a bookmark for each file, with that file's own bookmarks nested under it.
 */
public final class PdfChapterCombiner {
  private PdfChapterCombiner() {
  }

  public static void combine(List<Chapter> chapters, Path output) throws IOException {
    combine(chapters, output, null, message -> { });
  }

  /**
   * Combines the chapters into output. With a recognizer, scanned pages (pictures with no text) get
   * invisible text read from them, so the combined file can be searched. Returns how many pages
   * got text. progress hears what is being done.
   */
  public static int combine(List<Chapter> chapters, Path output, TextRecognizer recognizer,
      Consumer<String> progress) throws IOException {
    if (chapters.isEmpty()) {
      throw new IllegalArgumentException("There are no PDF files to combine.");
    }
    // Every document stays open until the combined file is saved, as it still reads from them.
    List<PDDocument> openDocuments = new ArrayList<>();
    Reader reader = new Reader(recognizer, progress, openDocuments);
    try (PDDocument combined = new PDDocument(IOUtils.createTempFileOnlyStreamCache())) {
      PDFMergerUtility merger = new PDFMergerUtility();
      for (Chapter chapter : chapters) {
        PDDocument chapterDocument = chapter.parts().size() == 1
            ? reader.open(chapter.parts().get(0).file())
            : joinParts(chapter.parts(), merger, reader, openDocuments);
        if (chapterDocument.getNumberOfPages() == 0) {
          continue;
        }
        putBookmarksUnder(chapterDocument, chapter.title());
        merger.appendDocument(combined, chapterDocument);
      }
      if (combined.getNumberOfPages() == 0) {
        throw new IOException("The PDF files have no pages.");
      }
      PDDocumentCatalog catalog = combined.getDocumentCatalog();
      catalog.setPageMode(PageMode.USE_OUTLINES);
      progress.accept("Saving " + output.getFileName() + "…");
      combined.save(output.toFile());
      return reader.pagesGivenText;
    } finally {
      for (PDDocument document : openDocuments) {
        document.close();
      }
      reader.deleteWorkFolder();
    }
  }

  /** One document of the parts, each part under a bookmark of its own title. */
  private static PDDocument joinParts(List<ChapterPart> parts, PDFMergerUtility merger,
      Reader reader, List<PDDocument> openDocuments) throws IOException {
    PDDocument joined = new PDDocument(IOUtils.createTempFileOnlyStreamCache());
    openDocuments.add(joined);
    for (ChapterPart part : parts) {
      PDDocument partDocument = reader.open(part.file());
      if (partDocument.getNumberOfPages() == 0) {
        continue;
      }
      putBookmarksUnder(partDocument, part.title());
      merger.appendDocument(joined, partDocument);
    }
    return joined;
  }

  /** Opens the source files, keeping them open, and gives scanned pages their text. */
  private static final class Reader {
    private final TextRecognizer recognizer;
    private final Consumer<String> progress;
    private final List<PDDocument> openDocuments;
    private Path workFolder;
    int pagesGivenText;

    Reader(TextRecognizer recognizer, Consumer<String> progress, List<PDDocument> openDocuments) {
      this.recognizer = recognizer;
      this.progress = progress;
      this.openDocuments = openDocuments;
    }

    PDDocument open(Path file) throws IOException {
      PDDocument document;
      try {
        progress.accept("Reading " + file.getFileName() + "…");
        document = Loader.loadPDF(file.toFile(), IOUtils.createTempFileOnlyStreamCache());
        openDocuments.add(document);
      } catch (IOException problem) {
        throw new IOException("Could not read " + file.getFileName() + ": " + problem.getMessage(), problem);
      }
      // A file with only an owner password (printing or copying limits) opens without one;
      // the combined file is saved without those limits.
      document.setAllSecurityToBeRemoved(true);
      if (recognizer != null) {
        if (workFolder == null) {
          workFolder = Files.createTempDirectory("pdf-chapter-combiner-text-");
        }
        pagesGivenText += SearchableText.addTo(document, recognizer, workFolder,
            file.getFileName().toString(), progress);
      }
      return document;
    }

    void deleteWorkFolder() {
      if (workFolder != null) {
        ChapterSources.deleteFolder(workFolder);
      }
    }
  }

  /**
   * Replaces the document's bookmarks with one bookmark to its first page, holding the old ones.
   * The merger then copies it into the combined file with the pages.
   */
  private static void putBookmarksUnder(PDDocument document, String title) {
    PDDocumentCatalog catalog = document.getDocumentCatalog();
    PDDocumentOutline oldOutline = catalog.getDocumentOutline();

    PDOutlineItem newItem = new PDOutlineItem();
    newItem.setTitle(title);
    PDPageFitDestination destination = new PDPageFitDestination();
    destination.setPage(document.getPage(0));
    newItem.setDestination(destination);

    if (oldOutline != null && oldOutline.getFirstChild() != null) {
      COSDictionary newDictionary = newItem.getCOSObject();
      COSDictionary oldDictionary = oldOutline.getCOSObject();
      COSBase first = oldDictionary.getDictionaryObject(COSName.FIRST);
      COSBase last = oldDictionary.getDictionaryObject(COSName.LAST);
      newDictionary.setItem(COSName.FIRST, first);
      newDictionary.setItem(COSName.LAST, last);
      int childCount = 0;
      for (PDOutlineItem child : oldOutline.children()) {
        child.getCOSObject().setItem(COSName.PARENT, newDictionary);
        childCount++;
      }
      // A negative count shows the bookmark closed, so the list of chapters stays short.
      newDictionary.setInt(COSName.COUNT, -childCount);
    }

    PDDocumentOutline newOutline = new PDDocumentOutline();
    newOutline.addLast(newItem);
    catalog.setDocumentOutline(newOutline);
  }
}
