package io.github.paulcarrick.pdfchaptercombiner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ChapterSourcesTest {
  @TempDir
  Path folder;

  private Path pdf(String name) throws IOException {
    return PdfChapterCombinerTest.makePdf(folder.resolve("made"), name, name, 1, List.of());
  }

  /** A zip of the entries: a name ending in "/" is a folder, else the bytes of the file. */
  private Path zip(String zipName, Map<String, byte[]> entries) throws IOException {
    Path zip = folder.resolve(zipName);
    try (OutputStream file = Files.newOutputStream(zip); ZipOutputStream output = new ZipOutputStream(file)) {
      for (Map.Entry<String, byte[]> entry : entries.entrySet()) {
        output.putNextEntry(new ZipEntry(entry.getKey()));
        output.write(entry.getValue());
        output.closeEntry();
      }
    }
    return zip;
  }

  private byte[] bytesOf(Path file) throws IOException {
    return Files.readAllBytes(file);
  }

  private Path unpackFolder() {
    return folder.resolve("unpacked");
  }

  @Test
  void aZipOfOnePdfIsUsedAsThatPdf() throws IOException {
    Path zip = zip("Notes.zip", Map.of("03_Field-notes.pdf", bytesOf(pdf("one.pdf"))));
    List<Chapter> chapters = ChapterSources.chaptersOf(List.of(zip), unpackFolder());

    assertEquals(1, chapters.size());
    Chapter chapter = chapters.get(0);
    assertEquals("Field notes", chapter.title());
    assertEquals(1, chapter.parts().size());
    assertTrue(Files.isRegularFile(chapter.parts().get(0).file()));
    assertTrue(chapter.parts().get(0).file().startsWith(unpackFolder()));
  }

  @Test
  void aFolderIsAChapterNamedAfterItWithAPartForEachPdf() throws IOException {
    Map<String, byte[]> entries = new LinkedHashMap<>();
    entries.put("02_The-Letters/", new byte[0]);
    entries.put("02_The-Letters/02 Second.pdf", bytesOf(pdf("second.pdf")));
    entries.put("02_The-Letters/01 First.pdf", bytesOf(pdf("first.pdf")));
    entries.put("02_The-Letters/notes.txt", "not a pdf".getBytes());
    entries.put("__MACOSX/02_The-Letters/._01 First.pdf", new byte[] {1, 2, 3});
    entries.put("02_The-Letters/.DS_Store", new byte[] {1});
    entries.put("Vol.2/Only one.pdf", bytesOf(pdf("only.pdf")));
    entries.put("01 Preface.pdf", bytesOf(pdf("preface.pdf")));
    Path zip = zip("Book.zip", entries);

    List<Chapter> chapters = ChapterSources.chaptersOf(List.of(zip), unpackFolder());

    assertEquals(List.of("Preface", "The Letters", "Vol.2"), chapters.stream().map(Chapter::title).toList());
    assertEquals(1, chapters.get(0).parts().size());
    assertEquals(List.of("First", "Second"),
        chapters.get(1).parts().stream().map(ChapterPart::title).toList());
    assertEquals("Book.zip: 02_The-Letters (2 PDFs)", chapters.get(1).description());
    assertEquals(List.of("Only one"), chapters.get(2).parts().stream().map(ChapterPart::title).toList());
  }

  @Test
  void pdfsAndZipsAreTakenInTheirOrder() throws IOException {
    Path zip = zip("Middle.zip", Map.of("Part/a.pdf", bytesOf(pdf("a.pdf")), "Part/b.pdf", bytesOf(pdf("b.pdf"))));
    Path first = pdf("First.pdf");
    Path last = pdf("Last.pdf");
    List<Chapter> chapters = ChapterSources.chaptersOf(List.of(first, zip, last), unpackFolder());
    assertEquals(List.of("First", "Part", "Last"), chapters.stream().map(Chapter::title).toList());
  }

  @Test
  void aZipFolderCombinesIntoNestedBookmarks() throws IOException {
    Path zip = zip("Letters.zip", Map.of(
        "Letters/01 First.pdf", bytesOf(pdf("first.pdf")),
        "Letters/02 Second.pdf", bytesOf(pdf("second.pdf"))));
    Path output = folder.resolve("combined.pdf");
    PdfChapterCombiner.combine(ChapterSources.chaptersOf(List.of(zip), unpackFolder()), output);

    try (PDDocument combined = Loader.loadPDF(output.toFile())) {
      List<PDOutlineItem> chapterItems =
          PdfChapterCombinerTest.children(combined.getDocumentCatalog().getDocumentOutline().children());
      assertEquals(List.of("Letters"), PdfChapterCombinerTest.titles(chapterItems));
      assertEquals(List.of("First", "Second"),
          PdfChapterCombinerTest.titles(PdfChapterCombinerTest.children(chapterItems.get(0).children())));
    }
  }

  @Test
  void refusesAZipWithNoPdfs() throws IOException {
    Path zip = zip("Empty.zip", Map.of("readme.txt", "hello".getBytes()));
    IOException problem = assertThrows(IOException.class,
        () -> ChapterSources.chaptersOf(List.of(zip), unpackFolder()));
    assertTrue(problem.getMessage().contains("Empty.zip has no PDF files"));
  }

  @Test
  void refusesAnEntryThatWouldLandOutsideItsFolder() throws IOException {
    Path zip = zip("Sneaky.zip", Map.of("../../escaped.pdf", bytesOf(pdf("x.pdf"))));
    IOException problem = assertThrows(IOException.class,
        () -> ChapterSources.chaptersOf(List.of(zip), unpackFolder()));
    assertTrue(problem.getMessage().contains("outside its folder"));
    assertTrue(Files.notExists(folder.resolve("escaped.pdf")));
  }

  @Test
  void refusesAFileThatIsNotReallyAZip() throws IOException {
    Path zip = folder.resolve("Broken.zip");
    Files.writeString(zip, "not a zip");
    IOException problem = assertThrows(IOException.class,
        () -> ChapterSources.chaptersOf(List.of(zip), unpackFolder()));
    assertTrue(problem.getMessage().contains("Broken.zip"));
  }
}
