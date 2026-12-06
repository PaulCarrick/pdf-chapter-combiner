package io.github.paulcarrick.pdfchaptercombiner;

import java.nio.file.Path;

/** One PDF file and the title of the chapter it becomes. */
public record Chapter(Path file, String title) {
  public static Chapter fromFile(Path file) {
    return new Chapter(file, ChapterTitles.fromFileName(file.getFileName().toString()));
  }
}
