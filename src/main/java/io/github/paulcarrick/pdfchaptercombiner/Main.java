package io.github.paulcarrick.pdfchaptercombiner;

import javax.swing.SwingUtilities;

/** Starts the window. */
public final class Main {
  private Main() {
  }

  public static void main(String[] arguments) {
    System.setProperty("apple.awt.application.name", "PDF Chapter Combiner");
    System.setProperty("apple.awt.application.appearance", "NSAppearanceNameAqua");
    SwingUtilities.invokeLater(() -> {
      Theme.install();
      new CombinerWindow().setVisible(true);
    });
  }
}
