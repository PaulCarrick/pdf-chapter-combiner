package io.github.paulcarrick.pdfchaptercombiner;

import java.awt.BorderLayout;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JEditorPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.event.HyperlinkEvent;

/** The help, shown in a window of its own beside the app (help.html, beside this class). */
public final class HelpWindow extends JDialog {
  private static HelpWindow shown;

  private HelpWindow(Window owner, TextRecognizer recognizer) {
    super(owner, "PDF Chapter Combiner Help", ModalityType.MODELESS);
    setDefaultCloseOperation(DISPOSE_ON_CLOSE);

    JEditorPane page = new JEditorPane();
    page.setContentType("text/html");
    page.setEditable(false);
    page.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, true);
    page.setFont(Theme.font(13.5f, false));
    page.setBackground(Theme.CARD_BACKGROUND);
    page.setBorder(BorderFactory.createEmptyBorder(22, 26, 26, 26));
    page.setText(helpText(recognizer));
    page.addHyperlinkListener(event -> {
      if (event.getEventType() != HyperlinkEvent.EventType.ACTIVATED) {
        return;
      }
      String address = event.getDescription();
      if (address.startsWith("#")) {
        page.scrollToReference(address.substring(1));
      } else {
        openInBrowser(address);
      }
    });
    page.setCaretPosition(0);

    JScrollPane scrollPane = new JScrollPane(page);
    scrollPane.setBorder(BorderFactory.createEmptyBorder());
    scrollPane.getVerticalScrollBar().setUnitIncrement(16);

    JPanel content = new JPanel(new BorderLayout());
    content.setBackground(Theme.CARD_BACKGROUND);
    content.add(scrollPane, BorderLayout.CENTER);
    setContentPane(content);

    getRootPane().registerKeyboardAction(event -> dispose(),
        KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);

    setMinimumSize(new Dimension(480, 360));
    setSize(720, 760);
    if (owner != null) {
      // Beside the app's window where there is room, else over it.
      int left = owner.getX() + owner.getWidth() + 12;
      int screenRight = owner.getGraphicsConfiguration().getBounds().x
          + owner.getGraphicsConfiguration().getBounds().width;
      if (left + getWidth() <= screenRight) {
        setLocation(left, owner.getY());
      } else {
        setLocationRelativeTo(owner);
      }
    }
  }

  /** Opens the help, or brings it to the front when it is open already. */
  public static void open(Window owner, TextRecognizer recognizer) {
    SwingUtilities.invokeLater(() -> {
      if (shown == null || !shown.isDisplayable()) {
        shown = new HelpWindow(owner, recognizer);
      }
      shown.setVisible(true);
      shown.toFront();
    });
  }

  /** The help page, with this copy's version, this computer's text recognition and its keys filled in. */
  static String helpText(TextRecognizer recognizer) {
    String version = HelpWindow.class.getPackage().getImplementationVersion();
    boolean isMac = Theme.isMac();
    return read("help.html")
        .replace("{{VERSION}}", version == null ? "(development copy)" : version)
        .replace("{{RECOGNIZER}}", recognizerSentence(recognizer))
        .replace("{{HELP_KEY}}", isMac ? ", or Command-?" : "")
        .replace("{{COMMAND}}", isMac ? "Command" : "Ctrl");
  }

  static String recognizerSentence(TextRecognizer recognizer) {
    if (recognizer == null) {
      return "On this computer, no text recognition was found, so the box is turned off and says "
          + "&ldquo;needs Tesseract&rdquo;. Install Tesseract and start the app again to use it.";
    }
    return "On this computer, scanned pages are read with <b>" + recognizer.name() + "</b>.";
  }

  private static String read(String name) {
    try (InputStream stream = HelpWindow.class.getResourceAsStream(name)) {
      if (stream == null) {
        return "<html><body><p>The help is missing from this copy of the app.</p></body></html>";
      }
      return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
    } catch (IOException problem) {
      throw new UncheckedIOException(problem);
    }
  }

  private static void openInBrowser(String address) {
    try {
      if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
        Desktop.getDesktop().browse(URI.create(address));
      }
    } catch (IOException | RuntimeException problem) {
      // No browser to open; the address is shown in the help, so it can be typed.
    }
  }
}
