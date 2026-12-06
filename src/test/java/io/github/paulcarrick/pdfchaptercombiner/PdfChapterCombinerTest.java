package io.github.paulcarrick.pdfchaptercombiner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.PageMode;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageDestination;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageFitDestination;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDDocumentOutline;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PdfChapterCombinerTest {
  @TempDir
  Path folder;

  @Test
  void eachFileBecomesAChapterWithItsOwnBookmarksUnderIt() throws IOException {
    Path first = makePdf("01_Opening.pdf", "Opening", 2, List.of());
    Path second = makePdf("02 Middle.pdf", "Middle", 3, List.of("Section A", "Section B"));
    Path third = makePdf("03-Closing.pdf", "Closing", 1, List.of());
    Path output = folder.resolve("combined.pdf");

    List<Chapter> chapters = List.of(
        Chapter.fromFile(first),
        Chapter.fromFile(second).withTitle("The Middle Part"),
        Chapter.fromFile(third));
    PdfChapterCombiner.combine(chapters, output);

    try (PDDocument combined = Loader.loadPDF(output.toFile())) {
      assertEquals(6, combined.getNumberOfPages());
      assertEquals(PageMode.USE_OUTLINES, combined.getDocumentCatalog().getPageMode());

      PDDocumentOutline outline = combined.getDocumentCatalog().getDocumentOutline();
      assertNotNull(outline);
      List<PDOutlineItem> chapterItems = children(outline.children());
      assertEquals(List.of("Opening", "The Middle Part", "Closing"), titles(chapterItems));
      assertEquals(List.of(0, 2, 5), pageIndexes(combined, chapterItems));

      assertTrue(children(chapterItems.get(0).children()).isEmpty());
      List<PDOutlineItem> sections = children(chapterItems.get(1).children());
      assertEquals(List.of("Section A", "Section B"), titles(sections));
      assertEquals(List.of(2, 3), pageIndexes(combined, sections));
      assertEquals(chapterItems.get(1).getCOSObject(), sections.get(0).getCOSObject().getCOSDictionary(COSName.PARENT));

      assertTrue(pageText(combined, 3).contains("Middle page 2"));
      assertTrue(pageText(combined, 5).contains("Closing page 1"));
    }
  }

  @Test
  void aChapterOfSeveralFilesHasABookmarkForEachFile() throws IOException {
    Path opening = makePdf("Opening.pdf", "Opening", 1, List.of());
    Path letterOne = makePdf("01 First letter.pdf", "First letter", 2, List.of("Greeting", "Body"));
    Path letterTwo = makePdf("02 Second letter.pdf", "Second letter", 1, List.of());
    Path output = folder.resolve("combined.pdf");

    Chapter letters = new Chapter("Letters", List.of(
        new ChapterPart(letterOne, "First letter"),
        new ChapterPart(letterTwo, "Second letter")), "letters.zip: Letters");
    PdfChapterCombiner.combine(List.of(Chapter.fromFile(opening), letters), output);

    try (PDDocument combined = Loader.loadPDF(output.toFile())) {
      assertEquals(4, combined.getNumberOfPages());
      List<PDOutlineItem> chapterItems = children(combined.getDocumentCatalog().getDocumentOutline().children());
      assertEquals(List.of("Opening", "Letters"), titles(chapterItems));
      assertEquals(List.of(0, 1), pageIndexes(combined, chapterItems));

      List<PDOutlineItem> partItems = children(chapterItems.get(1).children());
      assertEquals(List.of("First letter", "Second letter"), titles(partItems));
      assertEquals(List.of(1, 3), pageIndexes(combined, partItems));

      List<PDOutlineItem> letterBookmarks = children(partItems.get(0).children());
      assertEquals(List.of("Greeting", "Body"), titles(letterBookmarks));
      assertEquals(List.of(1, 2), pageIndexes(combined, letterBookmarks));
      assertTrue(pageText(combined, 3).contains("Second letter page 1"));
    }
  }

  @Test
  void refusesAnEmptyList() {
    assertThrows(IllegalArgumentException.class,
        () -> PdfChapterCombiner.combine(List.of(), folder.resolve("out.pdf")));
  }

  @Test
  void namesTheFileItCannotRead() throws IOException {
    Path broken = folder.resolve("broken.pdf");
    Files.writeString(broken, "not a pdf");
    IOException problem = assertThrows(IOException.class,
        () -> PdfChapterCombiner.combine(List.of(Chapter.fromFile(broken)), folder.resolve("out.pdf")));
    assertTrue(problem.getMessage().contains("broken.pdf"));
  }

  static Path makePdf(Path folder, String fileName, String label, int pages, List<String> bookmarkTitles)
      throws IOException {
    Path file = folder.resolve(fileName);
    Files.createDirectories(file.getParent());
    try (PDDocument document = new PDDocument()) {
      PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
      for (int pageNumber = 1; pageNumber <= pages; pageNumber++) {
        PDPage page = new PDPage();
        document.addPage(page);
        try (PDPageContentStream content = new PDPageContentStream(document, page)) {
          content.beginText();
          content.setFont(font, 18);
          content.newLineAtOffset(72, 700);
          content.showText(label + " page " + pageNumber);
          content.endText();
        }
      }
      if (!bookmarkTitles.isEmpty()) {
        PDDocumentOutline outline = new PDDocumentOutline();
        for (int index = 0; index < bookmarkTitles.size(); index++) {
          PDOutlineItem item = new PDOutlineItem();
          item.setTitle(bookmarkTitles.get(index));
          PDPageFitDestination destination = new PDPageFitDestination();
          destination.setPage(document.getPage(index));
          item.setDestination(destination);
          outline.addLast(item);
        }
        document.getDocumentCatalog().setDocumentOutline(outline);
      }
      document.save(file.toFile());
    }
    return file;
  }

  private Path makePdf(String fileName, String label, int pages, List<String> bookmarkTitles)
      throws IOException {
    return makePdf(folder, fileName, label, pages, bookmarkTitles);
  }

  static List<PDOutlineItem> children(Iterable<PDOutlineItem> items) {
    List<PDOutlineItem> list = new ArrayList<>();
    items.forEach(list::add);
    return list;
  }

  static List<String> titles(List<PDOutlineItem> items) {
    return items.stream().map(PDOutlineItem::getTitle).toList();
  }

  private static List<Integer> pageIndexes(PDDocument document, List<PDOutlineItem> items)
      throws IOException {
    List<Integer> indexes = new ArrayList<>();
    for (PDOutlineItem item : items) {
      PDPageDestination destination = (PDPageDestination) item.getDestination();
      indexes.add(document.getPages().indexOf(destination.getPage()));
    }
    return indexes;
  }

  private static String pageText(PDDocument document, int pageIndex) throws IOException {
    PDFTextStripper stripper = new PDFTextStripper();
    stripper.setStartPage(pageIndex + 1);
    stripper.setEndPage(pageIndex + 1);
    return stripper.getText(document);
  }
}
