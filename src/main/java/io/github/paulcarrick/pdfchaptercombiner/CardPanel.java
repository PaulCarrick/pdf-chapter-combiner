package io.github.paulcarrick.pdfchaptercombiner;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.RenderingHints;
import javax.swing.BorderFactory;
import javax.swing.JPanel;

/** A white card with rounded corners, a hairline border and a soft drop shadow. */
public class CardPanel extends JPanel {
  private static final int SHADOW_SIZE = 10;
  private static final int SHADOW_OFFSET = 3;

  public CardPanel(LayoutManager layout, int padding) {
    super(layout);
    setOpaque(false);
    setBorder(BorderFactory.createEmptyBorder(
        padding, padding + SHADOW_SIZE, padding + SHADOW_SIZE + SHADOW_OFFSET, padding + SHADOW_SIZE));
  }

  @Override
  protected void paintComponent(Graphics graphics) {
    Graphics2D painter = (Graphics2D) graphics.create();
    painter.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    int x = SHADOW_SIZE;
    int y = 0;
    int width = getWidth() - SHADOW_SIZE * 2;
    int height = getHeight() - SHADOW_SIZE - SHADOW_OFFSET;
    int arc = Theme.CARD_ARC;

    // A soft shadow: rings of faint dark, wider and fainter outwards.
    for (int ring = SHADOW_SIZE; ring >= 1; ring--) {
      int alpha = Math.max(1, (int) (14 * Math.pow(1 - ring / (double) (SHADOW_SIZE + 1), 2)));
      painter.setColor(new Color(17, 24, 39, alpha));
      painter.fillRoundRect(x - ring, y - ring / 2 + SHADOW_OFFSET, width + ring * 2, height + ring * 2,
          arc + ring * 2, arc + ring * 2);
    }

    painter.setColor(Theme.CARD_BACKGROUND);
    painter.fillRoundRect(x, y, width, height, arc, arc);
    painter.setColor(Theme.CARD_BORDER);
    painter.drawRoundRect(x, y, width - 1, height - 1, arc, arc);
    painter.dispose();
  }
}
