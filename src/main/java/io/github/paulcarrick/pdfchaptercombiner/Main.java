package io.github.paulcarrick.pdfchaptercombiner;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/** Starts the window. */
public final class Main {
  private Main() {
  }

  public static void main(String[] arguments) {
    System.setProperty("apple.awt.application.name", "PDF Chapter Combiner");
    SwingUtilities.invokeLater(() -> {
      try {
        UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
      } catch (Exception problem) {
        // The default look is fine.
      }
      new CombinerWindow().setVisible(true);
    });
  }
}
