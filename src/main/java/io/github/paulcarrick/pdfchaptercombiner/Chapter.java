package io.github.paulcarrick.pdfchaptercombiner;

import java.nio.file.Path;
import java.util.List;

/**
 * A chapter of the combined PDF: its title, the PDF files it is made of, and the name of the file
 * it came from (a PDF, or a zip file) to show in the list.
 * A chapter of one part has the part's bookmarks right under it; a chapter of several parts has a
 * bookmark for each part, holding that part's own bookmarks.
 */
public record Chapter(String title, List<ChapterPart> parts, String sourceName) {
  public Chapter {
    parts = List.copyOf(parts);
    if (parts.isEmpty()) {
      throw new IllegalArgumentException("A chapter needs at least one PDF file.");
    }
  }

  public static Chapter fromFile(Path file) {
    String fileName = file.getFileName().toString();
    String title = ChapterTitles.fromFileName(fileName);
    return new Chapter(title, List.of(new ChapterPart(file, title)), fileName);
  }

  public Chapter withTitle(String newTitle) {
    return new Chapter(newTitle, parts, sourceName);
  }

  /** What the list shows in its File column. */
  public String description() {
    return parts.size() == 1 ? sourceName : sourceName + " (" + parts.size() + " PDFs)";
  }
}
