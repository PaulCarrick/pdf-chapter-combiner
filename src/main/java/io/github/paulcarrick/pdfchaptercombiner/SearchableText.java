package io.github.paulcarrick.pdfchaptercombiner;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import javax.imageio.ImageIO;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.graphics.state.RenderingMode;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.util.Matrix;

/**
 * Makes scanned pages searchable: a page with no text of its own is drawn as a picture, its words
 * are read from the picture, and they are written onto the page as invisible text in the right
 * places. The page still shows the original scan; the text is there to search, select and copy.
 */
public final class SearchableText {
  private static final float RENDER_DOTS_PER_INCH = 300f;
  private static final String FONT_RESOURCE = "DejaVuSans.ttf";

  private SearchableText() {
  }

  /** Whether the page shows nothing a search could find: no text, but something drawn. */
  static boolean needsText(PDDocument document, int pageIndex) throws IOException {
    PDFTextStripper stripper = new PDFTextStripper();
    stripper.setStartPage(pageIndex + 1);
    stripper.setEndPage(pageIndex + 1);
    if (!stripper.getText(document).isBlank()) {
      return false;
    }
    PDResources resources = document.getPage(pageIndex).getResources();
    return resources != null && resources.getXObjectNames().iterator().hasNext();
  }

  /**
   * Adds invisible text to each page of the document that needs it. Returns how many pages got text.
   * progress hears a line for each page read.
   */
  public static int addTo(PDDocument document, TextRecognizer recognizer, Path workFolder,
      String documentName, Consumer<String> progress) throws IOException {
    List<Integer> pages = new ArrayList<>();
    for (int pageIndex = 0; pageIndex < document.getNumberOfPages(); pageIndex++) {
      if (needsText(document, pageIndex)) {
        pages.add(pageIndex);
      }
    }
    if (pages.isEmpty()) {
      return 0;
    }
    PDFRenderer renderer = new PDFRenderer(document);
    PDType0Font font = loadFont(document);
    int done = 0;
    for (int pageIndex : pages) {
      progress.accept("Reading the text of " + documentName + ", page " + (pageIndex + 1)
          + " (" + (++done) + " of " + pages.size() + " scanned pages)…");
      Path image = Files.createTempFile(workFolder, "page-", ".png");
      try {
        BufferedImage picture = renderer.renderImageWithDPI(pageIndex, RENDER_DOTS_PER_INCH, ImageType.RGB);
        ImageIO.write(picture, "png", image.toFile());
        Map<Path, List<RecognizedWord>> words = recognizer.recognize(List.of(image));
        writeInvisibleText(document, document.getPage(pageIndex), font, words.getOrDefault(image, List.of()));
      } finally {
        Files.deleteIfExists(image);
      }
    }
    // PDFBox trims the font to the letters used (and records which letter each one is) when its
    // document is saved. This document is copied into the combined one instead, so do it now.
    font.subset();
    return pages.size();
  }

  private static PDType0Font loadFont(PDDocument document) throws IOException {
    try (InputStream font = SearchableText.class.getResourceAsStream(FONT_RESOURCE)) {
      if (font == null) {
        throw new IOException("The font for the hidden text is missing from the app.");
      }
      return PDType0Font.load(document, font, true);
    }
  }

  /**
   * Writes the words invisibly over the page. The words' places are fractions of the page as it is
   * shown (after any turning of the page), so they are turned back into the page's own coordinates.
   */
  static void writeInvisibleText(PDDocument document, PDPage page, PDType0Font font,
      List<RecognizedWord> words) throws IOException {
    if (words.isEmpty()) {
      return;
    }
    PDRectangle box = page.getCropBox();
    int rotation = ((page.getRotation() % 360) + 360) % 360;
    boolean sideways = rotation == 90 || rotation == 270;
    float shownWidth = sideways ? box.getHeight() : box.getWidth();
    float shownHeight = sideways ? box.getWidth() : box.getHeight();

    try (PDPageContentStream content = new PDPageContentStream(document, page,
        PDPageContentStream.AppendMode.APPEND, true, true)) {
      content.beginText();
      content.setRenderingMode(RenderingMode.NEITHER);
      for (RecognizedWord word : words) {
        String text = printable(font, word.text());
        if (text.isEmpty()) {
          continue;
        }
        float wordWidth = (float) (word.width() * shownWidth);
        float wordHeight = (float) (word.height() * shownHeight);
        if (wordWidth <= 0 || wordHeight <= 0) {
          continue;
        }
        float fontSize = Math.max(1f, wordHeight);
        float naturalWidth = font.getStringWidth(text) / 1000f * fontSize;
        float stretch = naturalWidth > 0 ? wordWidth / naturalWidth * 100f : 100f;

        // The lower-left corner of the word on the page as shown, then on the page itself.
        float shownX = (float) (word.x() * shownWidth);
        float shownY = (float) (word.y() * shownHeight) + wordHeight * 0.2f;
        float[] place = unturn(shownX, shownY, rotation, box);
        content.setTextMatrix(Matrix.getRotateInstance(Math.toRadians(rotation), place[0], place[1]));
        content.setFont(font, fontSize);
        content.setHorizontalScaling(stretch);
        content.showText(text + " ");
      }
      content.endText();
    }
  }

  /** A point on the page as shown back to the page's own coordinates. */
  static float[] unturn(float shownX, float shownY, int rotation, PDRectangle box) {
    float left = box.getLowerLeftX();
    float bottom = box.getLowerLeftY();
    float width = box.getWidth();
    float height = box.getHeight();
    return switch (rotation) {
      case 90 -> new float[] {left + width - shownY, bottom + shownX};
      case 180 -> new float[] {left + width - shownX, bottom + height - shownY};
      case 270 -> new float[] {left + shownY, bottom + height - shownX};
      default -> new float[] {left + shownX, bottom + shownY};
    };
  }

  /**
   * The word as the font can write it: a letter the font lacks is written as its base letter when it
   * has one (so "Ἐν" is written "Εν", still found by a search), else left out.
   */
  static String printable(PDType0Font font, String word) {
    StringBuilder result = new StringBuilder();
    Normalizer.normalize(word, Normalizer.Form.NFC).codePoints().forEach(codePoint -> {
      if (canWrite(font, codePoint)) {
        result.appendCodePoint(codePoint);
        return;
      }
      String decomposed = Normalizer.normalize(new String(Character.toChars(codePoint)), Normalizer.Form.NFD);
      decomposed.codePoints()
          .filter(part -> Character.getType(part) != Character.NON_SPACING_MARK && canWrite(font, part))
          .forEach(result::appendCodePoint);
    });
    return result.toString().strip();
  }

  private static boolean canWrite(PDType0Font font, int codePoint) {
    try {
      return font.hasGlyph(codePoint);
    } catch (IOException problem) {
      return false;
    }
  }
}
