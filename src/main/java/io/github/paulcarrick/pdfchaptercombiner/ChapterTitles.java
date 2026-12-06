package io.github.paulcarrick.pdfchaptercombiner;

import java.util.regex.Pattern;

/** Makes a readable chapter title from a file name. */
public final class ChapterTitles {
  /**
   * A leading number that only orders the files: one padded with zeros ("01 Intro")
   * or followed by punctuation ("1. Intro", "2) Intro", "3 - Intro", "04_Intro").
   * A plain number followed by a space ("2 Corinthians") is kept, as it may be part of the title.
   */
  private static final Pattern LEADING_NUMBER =
      Pattern.compile("^(?:0\\d*\\s*[.):]*\\s+|\\d+\\s*[.):]+\\s*|\\d+\\s*[-_]+\\s*)");

  private ChapterTitles() {
  }

  public static String fromFileName(String fileName) {
    String name = fileName == null ? "" : fileName.strip();
    int lastSlash = Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\'));
    if (lastSlash >= 0) {
      name = name.substring(lastSlash + 1);
    }
    int lastDot = name.lastIndexOf('.');
    if (lastDot > 0) {
      name = name.substring(0, lastDot);
    }
    String withoutNumber = LEADING_NUMBER.matcher(name).replaceFirst("");
    String title = tidy(withoutNumber);
    if (title.isEmpty()) {
      title = tidy(name);
    }
    return title.isEmpty() ? "Untitled" : title;
  }

  private static String tidy(String text) {
    return text.replace('_', ' ').replace('-', ' ').replaceAll("\\s+", " ").strip();
  }
}
