package io.github.paulcarrick.pdfchaptercombiner;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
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
 * Combines PDF files into one. Each file becomes a chapter: a top-level bookmark pointing to
 * its first page, with the bookmarks the file already had nested under it.
 */
public final class PdfChapterCombiner {
  private PdfChapterCombiner() {
  }

  public static void combine(List<Chapter> chapters, Path output) throws IOException {
    if (chapters.isEmpty()) {
      throw new IllegalArgumentException("There are no PDF files to combine.");
    }
    List<PDDocument> sources = new ArrayList<>();
    try (PDDocument combined = new PDDocument(IOUtils.createTempFileOnlyStreamCache())) {
      PDFMergerUtility merger = new PDFMergerUtility();
      for (Chapter chapter : chapters) {
        PDDocument source = open(chapter.file());
        sources.add(source);
        if (source.getNumberOfPages() == 0) {
          continue;
        }
        putBookmarksUnderChapter(source, chapter.title());
        merger.appendDocument(combined, source);
      }
      if (combined.getNumberOfPages() == 0) {
        throw new IOException("The PDF files have no pages.");
      }
      PDDocumentCatalog catalog = combined.getDocumentCatalog();
      catalog.setPageMode(PageMode.USE_OUTLINES);
      combined.save(output.toFile());
    } finally {
      for (PDDocument source : sources) {
        source.close();
      }
    }
  }

  private static PDDocument open(Path file) throws IOException {
    try {
      PDDocument document = Loader.loadPDF(file.toFile(), IOUtils.createTempFileOnlyStreamCache());
      // A file with only an owner password (printing or copying limits) opens without one;
      // the combined file is saved without those limits.
      document.setAllSecurityToBeRemoved(true);
      return document;
    } catch (IOException problem) {
      throw new IOException("Could not read " + file.getFileName() + ": " + problem.getMessage(), problem);
    }
  }

  /**
   * Replaces the source's bookmarks with one bookmark for the chapter, holding the old ones.
   * The merger then copies it into the combined file with its pages.
   */
  private static void putBookmarksUnderChapter(PDDocument source, String title) {
    PDDocumentCatalog catalog = source.getDocumentCatalog();
    PDDocumentOutline oldOutline = catalog.getDocumentOutline();

    PDOutlineItem chapterItem = new PDOutlineItem();
    chapterItem.setTitle(title);
    PDPageFitDestination destination = new PDPageFitDestination();
    destination.setPage(source.getPage(0));
    chapterItem.setDestination(destination);

    if (oldOutline != null && oldOutline.getFirstChild() != null) {
      COSDictionary chapterDictionary = chapterItem.getCOSObject();
      COSDictionary oldDictionary = oldOutline.getCOSObject();
      COSBase first = oldDictionary.getDictionaryObject(COSName.FIRST);
      COSBase last = oldDictionary.getDictionaryObject(COSName.LAST);
      chapterDictionary.setItem(COSName.FIRST, first);
      chapterDictionary.setItem(COSName.LAST, last);
      int childCount = 0;
      for (PDOutlineItem child : oldOutline.children()) {
        child.getCOSObject().setItem(COSName.PARENT, chapterDictionary);
        childCount++;
      }
      // A negative count shows the chapter closed, so the list of chapters stays short.
      chapterDictionary.setInt(COSName.COUNT, -childCount);
    }

    PDDocumentOutline newOutline = new PDDocumentOutline();
    newOutline.addLast(chapterItem);
    catalog.setDocumentOutline(newOutline);
  }
}
