package io.github.paulcarrick.pdfchaptercombiner;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.PDFTextStripperByArea;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SearchableTextTest {
  private static final String[] LINES = {
      "In the beginning God created", "the heavens and the earth.", "Chapter one of the scanned book"};

  @TempDir
  Path folder;

  /** A PDF whose only page is a picture of some lines of text, as a scanner makes. */
  private Path scannedPdf(String name, int rotation) throws IOException {
    int width = 1275;
    int height = 1650;
    BufferedImage picture = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
    Graphics2D painter = picture.createGraphics();
    painter.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    painter.setColor(Color.WHITE);
    painter.fillRect(0, 0, width, height);
    painter.setColor(Color.BLACK);
    painter.setFont(new Font(Font.SERIF, Font.PLAIN, 56));
    for (int line = 0; line < LINES.length; line++) {
      painter.drawString(LINES[line], 140, 300 + line * 110);
    }
    painter.dispose();

    Path file = folder.resolve(name);
    try (PDDocument document = new PDDocument()) {
      PDPage page = new PDPage(PDRectangle.LETTER);
      page.setRotation(rotation);
      document.addPage(page);
      PDImageXObject image = LosslessFactory.createFromImage(document, picture);
      try (PDPageContentStream content = new PDPageContentStream(document, page)) {
        content.drawImage(image, 0, 0, PDRectangle.LETTER.getWidth(), PDRectangle.LETTER.getHeight());
      }
      document.save(file.toFile());
    }
    return file;
  }

  /** A recognizer that "reads" the same two words on every image, at known places. */
  private static final TextRecognizer FAKE = new TextRecognizer() {
    @Override
    public String name() {
      return "Fake";
    }

    @Override
    public Map<Path, List<RecognizedWord>> recognize(List<Path> images) {
      Map<Path, List<RecognizedWord>> words = new LinkedHashMap<>();
      for (Path image : images) {
        words.put(image, List.of(
            new RecognizedWord("Beginning", 0.10, 0.80, 0.30, 0.03),
            new RecognizedWord("Ἐν", 0.50, 0.80, 0.08, 0.03)));
      }
      return words;
    }
  };

  @Test
  void aScannedPageGetsInvisibleTextWhereTheWordsAre() throws IOException {
    Path scanned = scannedPdf("scan.pdf", 0);
    Path output = folder.resolve("combined.pdf");
    BufferedImage before;
    try (PDDocument original = Loader.loadPDF(scanned.toFile())) {
      before = new PDFRenderer(original).renderImageWithDPI(0, 36);
    }

    int pages = PdfChapterCombiner.combine(List.of(Chapter.fromFile(scanned)), output, FAKE, message -> { });
    assertEquals(1, pages);

    try (PDDocument combined = Loader.loadPDF(output.toFile())) {
      String text = new PDFTextStripper().getText(combined);
      assertTrue(text.contains("Beginning"), text);
      // The font has no "Ἐ", so it is written as its base letter "Ε".
      assertTrue(text.contains("Εν"), text);

      // The word is where the recognizer found it: 10% from the left, 80% up the page.
      PDFTextStripperByArea area = new PDFTextStripperByArea();
      PDRectangle page = combined.getPage(0).getMediaBox();
      area.addRegion("word", new java.awt.geom.Rectangle2D.Float(
          0.09f * page.getWidth(), (1 - 0.84f) * page.getHeight(), 0.33f * page.getWidth(), 0.05f * page.getHeight()));
      area.extractRegions(combined.getPage(0));
      assertTrue(area.getTextForRegion("word").contains("Beginning"), area.getTextForRegion("word"));

      // The page looks just as it did.
      BufferedImage after = new PDFRenderer(combined).renderImageWithDPI(0, 36);
      assertArrayEquals(pixels(before), pixels(after));
    }
  }

  @Test
  void aPageWithTextOfItsOwnIsLeftAlone() throws IOException {
    Path typed = PdfChapterCombinerTest.makePdf(folder, "typed.pdf", "Typed", 1, List.of());
    Path output = folder.resolve("combined.pdf");
    assertEquals(0, PdfChapterCombiner.combine(List.of(Chapter.fromFile(typed)), output, FAKE, message -> { }));
    try (PDDocument combined = Loader.loadPDF(output.toFile())) {
      assertFalse(new PDFTextStripper().getText(combined).contains("Beginning"));
    }
  }

  @Test
  void placesOnATurnedPageAreTurnedBack() {
    PDRectangle box = new PDRectangle(0, 0, 600, 800);
    assertArrayEquals(new float[] {10, 20}, SearchableText.unturn(10, 20, 0, box));
    assertArrayEquals(new float[] {580, 10}, SearchableText.unturn(10, 20, 90, box));
    assertArrayEquals(new float[] {590, 780}, SearchableText.unturn(10, 20, 180, box));
    assertArrayEquals(new float[] {20, 790}, SearchableText.unturn(10, 20, 270, box));
  }

  @Test
  void readsTheVisionHelpersAnswer() {
    String line = "{\"image\":\"/tmp/a.png\",\"words\":[{\"text\":\"Hello\",\"x\":0.1,\"y\":0.9,\"width\":0.2,"
        + "\"height\":0.03},{\"height\":0.03,\"width\":0.05,\"y\":0.9,\"x\":0.35,\"text\":\"\\\"w\\u00f6rld\\\"\"}]}";
    List<RecognizedWord> words = TextRecognizers.HelperRecognizer.parseWords(line);
    assertEquals(List.of(new RecognizedWord("Hello", 0.1, 0.9, 0.2, 0.03),
        new RecognizedWord("\"wörld\"", 0.35, 0.9, 0.05, 0.03)), words);
  }

  @Test
  void readsTesseractsTable() {
    String table = String.join("\n",
        "level\tpage_num\tblock_num\tpar_num\tline_num\tword_num\tleft\ttop\twidth\theight\tconf\ttext",
        "1\t1\t0\t0\t0\t0\t0\t0\t1000\t2000\t-1\t",
        "5\t1\t1\t1\t1\t1\t100\t200\t300\t50\t96.5\tGenesis",
        "5\t1\t1\t1\t1\t2\t450\t200\t60\t50\t95\t ");
    assertEquals(List.of(new RecognizedWord("Genesis", 0.1, 1 - 250 / 2000.0, 0.3, 0.025)),
        TextRecognizers.TesseractRecognizer.parseTable(table, 1000, 2000));
  }

  /** With Apple Vision, Windows' text recognition or Tesseract on this computer, a real scan is read and can be searched. */
  @Test
  void aRealRecognizerMakesAScanSearchable() throws IOException {
    Optional<TextRecognizer> recognizer = TextRecognizers.find();
    assumeTrue(recognizer.isPresent(), "No text recognizer on this computer");
    for (int rotation : new int[] {0, 90}) {
      Path scanned = scannedPdf("scan-" + rotation + ".pdf", rotation);
      Path output = folder.resolve("combined-" + rotation + ".pdf");
      assertEquals(1, PdfChapterCombiner.combine(List.of(Chapter.fromFile(scanned)), output,
          recognizer.get(), message -> { }));
      try (PDDocument combined = Loader.loadPDF(output.toFile())) {
        String text = new PDFTextStripper().getText(combined).replaceAll("\\s+", " ");
        assertTrue(text.contains("In the beginning God created"), rotation + ": " + text);
        assertTrue(text.contains("heavens and the earth"), rotation + ": " + text);
      }
    }
  }

  private static int[] pixels(BufferedImage image) {
    return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
  }
}
