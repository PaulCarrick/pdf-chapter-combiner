import java.awt.BasicStroke;
import java.awt.geom.Line2D;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * Draws the app icon at the sizes a macOS icon set needs, into the folder given.
 * Run: java MakeIcon.java folder.iconset
 */
public class MakeIcon {
  public static void main(String[] arguments) throws Exception {
    File folder = new File(arguments[0]);
    folder.mkdirs();
    int[] sizes = {16, 32, 128, 256, 512};
    for (int size : sizes) {
      write(draw(size), new File(folder, "icon_" + size + "x" + size + ".png"));
      write(draw(size * 2), new File(folder, "icon_" + size + "x" + size + "@2x.png"));
    }
  }

  private static void write(BufferedImage image, File file) throws Exception {
    ImageIO.write(image, "png", file);
  }

  /** A rounded indigo square (with the margin macOS icons have) holding the document stack. */
  private static BufferedImage draw(int size) {
    BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
    Graphics2D painter = image.createGraphics();
    painter.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    painter.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    float margin = size * 0.1f;
    float side = size - margin * 2;
    float arc = side * 0.45f;

    // A soft shadow under the square.
    for (int ring = 6; ring >= 1; ring--) {
      float spread = size * 0.006f * ring;
      painter.setColor(new Color(17, 24, 39, 6));
      painter.fill(new RoundRectangle2D.Float(margin - spread, margin - spread + size * 0.012f,
          side + spread * 2, side + spread * 2, arc + spread, arc + spread));
    }

    painter.setPaint(new GradientPaint(0, margin, new Color(0x6366F1), 0, margin + side, new Color(0x4338CA)));
    painter.fill(new RoundRectangle2D.Float(margin, margin, side, side, arc, arc));

    // Two pages: the back one outlined in white, the front one solid white with indigo lines.
    float unit = side / 24f;
    float originX = margin + unit * 0.5f;
    float originY = margin + unit * 0.2f;
    painter.setStroke(new BasicStroke(1.6f * unit, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    painter.setColor(new Color(255, 255, 255, 170));
    painter.draw(new RoundRectangle2D.Float(originX + 9 * unit, originY + 4 * unit, 10 * unit, 13 * unit,
        3 * unit, 3 * unit));
    painter.setColor(Color.WHITE);
    painter.fill(new RoundRectangle2D.Float(originX + 4.2f * unit, originY + 6.2f * unit, 11.6f * unit,
        14.6f * unit, 3.6f * unit, 3.6f * unit));
    painter.setColor(new Color(0x4F46E5));
    painter.setStroke(new BasicStroke(1.4f * unit, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    for (int line = 0; line < 3; line++) {
      float lineY = originY + (10.8f + line * 3f) * unit;
      painter.draw(new Line2D.Float(originX + 7f * unit, lineY,
          originX + (line == 2 ? 10.5f : 13f) * unit, lineY));
    }
    painter.dispose();
    return image;
  }
}
