package io.github.paulcarrick.pdfchaptercombiner;

import java.util.regex.Pattern;

/** Makes a readable chapter title from a file or folder name. */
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

  /** A title from a file name: its extension is dropped. */
  public static String fromFileName(String fileName) {
    String name = lastPart(fileName);
    int lastDot = name.lastIndexOf('.');
    if (lastDot > 0) {
      name = name.substring(0, lastDot);
    }
    return fromName(name);
  }

  /** A title from a folder name: kept whole, as a dot in it is part of the name. */
  public static String fromFolderName(String folderName) {
    return fromName(lastPart(folderName));
  }

  private static String fromName(String name) {
    String withoutNumber = LEADING_NUMBER.matcher(name).replaceFirst("");
    String title = tidy(withoutNumber);
    if (title.isEmpty()) {
      title = tidy(name);
    }
    return title.isEmpty() ? "Untitled" : title;
  }

  private static String lastPart(String path) {
    String name = path == null ? "" : path.strip();
    while (name.endsWith("/") || name.endsWith("\\")) {
      name = name.substring(0, name.length() - 1);
    }
    int lastSlash = Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\'));
    return lastSlash >= 0 ? name.substring(lastSlash + 1) : name;
  }

  private static String tidy(String text) {
    return text.replace('_', ' ').replace('-', ' ').replaceAll("\\s+", " ").strip();
  }
}
