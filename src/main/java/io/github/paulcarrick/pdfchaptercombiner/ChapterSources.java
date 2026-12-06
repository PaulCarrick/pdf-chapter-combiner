package io.github.paulcarrick.pdfchaptercombiner;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;

/**
 * Turns the files a person picks into chapters. A PDF is one chapter. A zip file is unpacked into
 * a folder of its own:
 * <ul>
 *   <li>each PDF at the top of the zip is a chapter, as if it had been picked by itself;</li>
 *   <li>each folder at the top of the zip is a chapter named after the folder, holding the PDFs
 *       in it (and in folders below it), each a part named after its file.</li>
 * </ul>
 * Both are listed in the order of their names. Files that are not PDFs, and the hidden files a
 * Mac adds to zips ("__MACOSX", "._name", ".DS_Store"), are left out.
 */
public final class ChapterSources {
  private static final Comparator<String> BY_NAME =
      String.CASE_INSENSITIVE_ORDER.thenComparing(Comparator.naturalOrder());

  private ChapterSources() {
  }

  public static boolean isPdf(Path file) {
    return hasExtension(file, ".pdf");
  }

  public static boolean isZip(Path file) {
    return hasExtension(file, ".zip");
  }

  private static boolean hasExtension(Path file, String extension) {
    return file.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(extension);
  }

  /** The chapters of the files, in their order. Zip files are unpacked into unpackFolder. */
  public static List<Chapter> chaptersOf(List<Path> files, Path unpackFolder) throws IOException {
    List<Chapter> chapters = new ArrayList<>();
    for (Path file : files) {
      if (isZip(file)) {
        chapters.addAll(chaptersOfZip(file, unpackFolder));
      } else if (isPdf(file)) {
        chapters.add(Chapter.fromFile(file));
      }
    }
    return chapters;
  }

  public static List<Chapter> chaptersOfZip(Path zip, Path unpackFolder) throws IOException {
    String zipName = zip.getFileName().toString();
    Files.createDirectories(unpackFolder);
    Path target = Files.createTempDirectory(unpackFolder, "zip-");

    // Top-level name (a PDF's name or a folder's name) to the PDFs under it, by their path in the zip.
    Map<String, Map<String, Path>> groups = new TreeMap<>(BY_NAME);
    Map<String, Boolean> isFolder = new TreeMap<>(BY_NAME);
    try (ZipFile zipFile = new ZipFile(zip.toFile())) {
      Enumeration<? extends ZipEntry> entries = zipFile.entries();
      while (entries.hasMoreElements()) {
        ZipEntry entry = entries.nextElement();
        String entryName = entry.getName().replace('\\', '/');
        if (entry.isDirectory() || isHidden(entryName) || !entryName.toLowerCase(Locale.ROOT).endsWith(".pdf")) {
          continue;
        }
        String trimmed = entryName.replaceFirst("^/+", "");
        Path destination = target.resolve(trimmed).normalize();
        if (!destination.startsWith(target)) {
          throw new IOException(zipName + " has a file that would be unpacked outside its folder: " + entryName);
        }
        Files.createDirectories(destination.getParent());
        try (InputStream input = zipFile.getInputStream(entry)) {
          Files.copy(input, destination);
        }
        int slash = trimmed.indexOf('/');
        String topName = slash < 0 ? trimmed : trimmed.substring(0, slash);
        groups.computeIfAbsent(topName, name -> new TreeMap<>(BY_NAME)).put(trimmed, destination);
        isFolder.put(topName, slash >= 0);
      }
    } catch (ZipException problem) {
      throw new IOException(zipName + " is not a zip file that can be read: " + problem.getMessage(), problem);
    }
    if (groups.isEmpty()) {
      throw new IOException(zipName + " has no PDF files in it.");
    }

    List<Chapter> chapters = new ArrayList<>();
    for (Map.Entry<String, Map<String, Path>> group : groups.entrySet()) {
      String topName = group.getKey();
      if (!isFolder.get(topName)) {
        Path file = group.getValue().values().iterator().next();
        String title = ChapterTitles.fromFileName(topName);
        chapters.add(new Chapter(title, List.of(new ChapterPart(file, title)), zipName + ": " + topName));
        continue;
      }
      List<ChapterPart> parts = new ArrayList<>();
      for (Map.Entry<String, Path> pdf : group.getValue().entrySet()) {
        parts.add(new ChapterPart(pdf.getValue(), ChapterTitles.fromFileName(pdf.getKey())));
      }
      chapters.add(new Chapter(ChapterTitles.fromFolderName(topName), parts, zipName + ": " + topName));
    }
    return chapters;
  }

  private static boolean isHidden(String entryName) {
    for (String part : entryName.split("/")) {
      boolean isDots = part.equals(".") || part.equals("..");
      if (part.equals("__MACOSX") || (part.startsWith(".") && !isDots)) {
        return true;
      }
    }
    return false;
  }

  /** Deletes a folder and everything in it, quietly. */
  public static void deleteFolder(Path folder) {
    if (!Files.exists(folder)) {
      return;
    }
    try (var paths = Files.walk(folder)) {
      paths.sorted(Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
    } catch (IOException problem) {
      // A temporary folder left behind is not worth stopping for.
    }
  }
}
