package io.github.paulcarrick.pdfchaptercombiner;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds a text recognizer on this computer: Apple Vision on a Mac (through the small vision-ocr
 * helper built with the app), else Tesseract if it is installed.
 */
public final class TextRecognizers {
  public static final String VISION_HELPER = "vision-ocr";
  private static final long SECONDS_PER_IMAGE = 120;

  private TextRecognizers() {
  }

  public static Optional<TextRecognizer> find() {
    Optional<Path> visionHelper = findVisionHelper();
    if (visionHelper.isPresent()) {
      return Optional.of(new VisionRecognizer(visionHelper.get()));
    }
    return findTesseract().map(TesseractRecognizer::new);
  }

  /** The helper beside the app's jar (as in the Mac app), or one named by a system property. */
  static Optional<Path> findVisionHelper() {
    String named = System.getProperty("pdfchaptercombiner.visionHelper");
    if (named != null && Files.isExecutable(Path.of(named))) {
      return Optional.of(Path.of(named));
    }
    try {
      Path codeLocation = Path.of(TextRecognizers.class.getProtectionDomain().getCodeSource().getLocation().toURI());
      Path folder = Files.isDirectory(codeLocation) ? codeLocation : codeLocation.getParent();
      for (Path candidate : List.of(folder.resolve(VISION_HELPER), folder.getParent().resolve(VISION_HELPER))) {
        if (Files.isExecutable(candidate)) {
          return Optional.of(candidate);
        }
      }
    } catch (URISyntaxException | RuntimeException problem) {
      // No helper beside the code.
    }
    return Optional.empty();
  }

  /** Tesseract on the path, or where Homebrew and Linux put it (apps opened from the Finder get a short path). */
  static Optional<Path> findTesseract() {
    List<Path> places = new ArrayList<>();
    String path = System.getenv("PATH");
    if (path != null) {
      for (String folder : path.split(java.io.File.pathSeparator)) {
        places.add(Path.of(folder, "tesseract"));
        places.add(Path.of(folder, "tesseract.exe"));
      }
    }
    places.add(Path.of("/opt/homebrew/bin/tesseract"));
    places.add(Path.of("/usr/local/bin/tesseract"));
    places.add(Path.of("/usr/bin/tesseract"));
    places.add(Path.of("C:\\Program Files\\Tesseract-OCR\\tesseract.exe"));
    return places.stream().filter(Files::isExecutable).findFirst();
  }

  private static String run(List<String> command, int imageCount) throws IOException {
    Process process = new ProcessBuilder(command).redirectErrorStream(false).start();
    process.getOutputStream().close();
    StringBuilder output = new StringBuilder();
    Thread errorDrain = new Thread(() -> {
      try {
        process.getErrorStream().transferTo(java.io.OutputStream.nullOutputStream());
      } catch (IOException ignored) {
        // Nothing to do with the error output.
      }
    });
    errorDrain.start();
    try (BufferedReader reader = new BufferedReader(
        new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
      String line;
      while ((line = reader.readLine()) != null) {
        output.append(line).append('\n');
      }
    }
    try {
      if (!process.waitFor(SECONDS_PER_IMAGE * Math.max(1, imageCount), TimeUnit.SECONDS)) {
        process.destroyForcibly();
        throw new IOException("Text recognition took too long.");
      }
      if (process.exitValue() != 0) {
        throw new IOException("Text recognition failed (" + command.get(0) + " ended with " + process.exitValue() + ").");
      }
    } catch (InterruptedException interruption) {
      process.destroyForcibly();
      Thread.currentThread().interrupt();
      throw new IOException("Text recognition was stopped.", interruption);
    }
    return output.toString();
  }

  /** Apple's Vision framework, through the vision-ocr helper (see src/main/swift/VisionOcr.swift). */
  static final class VisionRecognizer implements TextRecognizer {
    private static final Pattern WORD = Pattern.compile(
        "\\{[^{}]*?\"text\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"[^{}]*\\}");
    private static final Pattern NUMBER_FIELD = Pattern.compile(
        "\"(x|y|width|height)\"\\s*:\\s*(-?[0-9.eE+-]+)");
    private static final Path ARCH_COMMAND = Path.of("/usr/bin/arch");
    private final Path helper;

    VisionRecognizer(Path helper) {
      this.helper = helper;
    }

    @Override
    public String name() {
      return "Apple Vision";
    }

    @Override
    public Map<Path, List<RecognizedWord>> recognize(List<Path> images) throws IOException {
      List<String> command = new ArrayList<>();
      // The helper is built for both kinds of Mac. Started straight from an Intel Java running
      // through Rosetta, macOS would choose its Intel half, which cannot read text there; macOS's
      // arch command runs the Apple Silicon half where the Mac has one, else the Intel half.
      if (Files.isExecutable(ARCH_COMMAND)) {
        command.addAll(List.of(ARCH_COMMAND.toString(), "-arm64", "-x86_64"));
      }
      command.add(helper.toString());
      images.forEach(image -> command.add(image.toString()));
      String output = run(command, images.size());
      Map<Path, List<RecognizedWord>> words = new LinkedHashMap<>();
      String[] lines = output.split("\n");
      for (int index = 0; index < images.size(); index++) {
        String line = index < lines.length ? lines[index] : "";
        if (line.contains("\"error\"")) {
          throw new IOException("Apple Vision could not read a page image.");
        }
        words.put(images.get(index), parseWords(line));
      }
      return words;
    }

    /** The words of one line of the helper's JSON (a small reader for its fixed, flat shape). */
    static List<RecognizedWord> parseWords(String line) {
      List<RecognizedWord> words = new ArrayList<>();
      Matcher word = WORD.matcher(line);
      while (word.find()) {
        String object = word.group();
        Map<String, Double> numbers = new LinkedHashMap<>();
        Matcher number = NUMBER_FIELD.matcher(object);
        while (number.find()) {
          numbers.put(number.group(1), Double.parseDouble(number.group(2)));
        }
        if (numbers.size() == 4) {
          words.add(new RecognizedWord(unescape(word.group(1)), numbers.get("x"), numbers.get("y"),
              numbers.get("width"), numbers.get("height")));
        }
      }
      return words;
    }

    private static String unescape(String text) {
      StringBuilder result = new StringBuilder();
      for (int index = 0; index < text.length(); index++) {
        char character = text.charAt(index);
        if (character != '\\' || index + 1 >= text.length()) {
          result.append(character);
          continue;
        }
        char next = text.charAt(++index);
        switch (next) {
          case 'n' -> result.append('\n');
          case 't' -> result.append('\t');
          case 'r' -> result.append('\r');
          case 'b' -> result.append('\b');
          case 'f' -> result.append('\f');
          case 'u' -> {
            result.append((char) Integer.parseInt(text.substring(index + 1, index + 5), 16));
            index += 4;
          }
          default -> result.append(next);
        }
      }
      return result.toString();
    }
  }

  /** Tesseract (free, open source), run once per image, reading its table of words. */
  static final class TesseractRecognizer implements TextRecognizer {
    private final Path tesseract;

    TesseractRecognizer(Path tesseract) {
      this.tesseract = tesseract;
    }

    @Override
    public String name() {
      return "Tesseract";
    }

    @Override
    public Map<Path, List<RecognizedWord>> recognize(List<Path> images) throws IOException {
      Map<Path, List<RecognizedWord>> words = new LinkedHashMap<>();
      for (Path image : images) {
        String table = run(List.of(tesseract.toString(), image.toString(), "stdout", "tsv"), 1);
        java.awt.Dimension size = imageSize(image);
        words.put(image, parseTable(table, size.width, size.height));
      }
      return words;
    }

    private static java.awt.Dimension imageSize(Path image) throws IOException {
      java.awt.image.BufferedImage picture = javax.imageio.ImageIO.read(image.toFile());
      if (picture == null) {
        throw new IOException("Could not read a page image.");
      }
      return new java.awt.Dimension(picture.getWidth(), picture.getHeight());
    }

    /** Tesseract's table: level, page, block, paragraph, line, word, left, top, width, height, confidence, text. */
    static List<RecognizedWord> parseTable(String table, int imageWidth, int imageHeight) {
      List<RecognizedWord> words = new ArrayList<>();
      for (String row : table.split("\n")) {
        String[] cells = row.split("\t", -1);
        if (cells.length < 12 || !cells[0].equals("5")) {
          continue;
        }
        String text = cells[11].strip();
        double confidence = Double.parseDouble(cells[10]);
        if (text.isEmpty() || confidence < 0) {
          continue;
        }
        double left = Double.parseDouble(cells[6]);
        double top = Double.parseDouble(cells[7]);
        double width = Double.parseDouble(cells[8]);
        double height = Double.parseDouble(cells[9]);
        words.add(new RecognizedWord(text, left / imageWidth, 1 - (top + height) / imageHeight,
            width / imageWidth, height / imageHeight));
      }
      return words;
    }
  }
}
