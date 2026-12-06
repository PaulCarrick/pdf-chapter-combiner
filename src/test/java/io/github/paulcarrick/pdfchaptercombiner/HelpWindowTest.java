package io.github.paulcarrick.pdfchaptercombiner;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class HelpWindowTest {
  private static final TextRecognizer SAMPLE = new TextRecognizer() {
    @Override
    public String name() {
      return "Sample Reader";
    }

    @Override
    public Map<Path, List<RecognizedWord>> recognize(List<Path> images) {
      return Map.of();
    }
  };

  @Test
  void everyPlaceholderIsFilledIn() {
    for (TextRecognizer recognizer : new TextRecognizer[] {SAMPLE, null}) {
      String help = HelpWindow.helpText(recognizer);
      assertFalse(help.contains("{{"), help);
      assertTrue(help.contains("PDF Chapter Combiner Help"));
    }
    assertTrue(HelpWindow.helpText(SAMPLE).contains("<b>Sample Reader</b>"));
    assertTrue(HelpWindow.helpText(null).contains("needs Tesseract"));
  }

  @Test
  void everyLinkInTheContentsLeadsToASection() {
    String help = HelpWindow.helpText(SAMPLE);
    Matcher link = Pattern.compile("href=\"#([a-z]+)\"").matcher(help);
    int links = 0;
    while (link.find()) {
      links++;
      assertTrue(help.contains("<a name=\"" + link.group(1) + "\">"), "No section named " + link.group(1));
    }
    assertTrue(links >= 8, "Only " + links + " links in the contents");
  }
}
