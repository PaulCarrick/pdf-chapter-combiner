package io.github.paulcarrick.pdfchaptercombiner;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.Icon;

/** Small drawn pictures, so the app needs no image files. */
public final class Icons {
  private Icons() {
  }

  /** Two pages stacked, the front one with lines of text, in a soft square. */
  public static void drawDocumentStack(Graphics2D painter, int x, int y, int size, Color ink, Color fill) {
    Graphics2D drawing = (Graphics2D) painter.create();
    drawing.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    float unit = size / 24f;
    drawing.setColor(fill);
    drawing.fillRoundRect(x, y, size, size, Math.round(8 * unit), Math.round(8 * unit));
    drawing.setStroke(new BasicStroke(Math.max(1.2f, 1.5f * unit), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    drawing.setColor(ink);
    drawing.drawRoundRect(Math.round(x + 9 * unit), Math.round(y + 4 * unit), Math.round(10 * unit),
        Math.round(13 * unit), Math.round(3 * unit), Math.round(3 * unit));
    drawing.setColor(fill);
    drawing.fillRoundRect(Math.round(x + 5 * unit), Math.round(y + 7 * unit), Math.round(10 * unit),
        Math.round(13 * unit), Math.round(3 * unit), Math.round(3 * unit));
    drawing.setColor(ink);
    drawing.drawRoundRect(Math.round(x + 5 * unit), Math.round(y + 7 * unit), Math.round(10 * unit),
        Math.round(13 * unit), Math.round(3 * unit), Math.round(3 * unit));
    for (int line = 0; line < 3; line++) {
      float lineY = y + (11 + line * 3) * unit;
      drawing.drawLine(Math.round(x + 7.5f * unit), Math.round(lineY),
          Math.round(x + (line == 2 ? 10.5f : 12.5f) * unit), Math.round(lineY));
    }
    drawing.dispose();
  }

  /** The app's badge: a document stack in white on the accent colour. */
  public static Icon appBadge(int size) {
    return new Icon() {
      @Override
      public void paintIcon(Component component, Graphics graphics, int x, int y) {
        drawDocumentStack((Graphics2D) graphics, x, y, size, Color.WHITE, Theme.ACCENT);
      }

      @Override
      public int getIconWidth() {
        return size;
      }

      @Override
      public int getIconHeight() {
        return size;
      }
    };
  }
}
