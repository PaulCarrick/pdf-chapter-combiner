package io.github.paulcarrick.pdfchaptercombiner;

import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;
import com.formdev.flatlaf.fonts.inter.FlatInterFont;
import java.awt.Color;
import java.awt.Font;
import java.util.Map;
import javax.swing.UIManager;

/** The look of the app: a light, clean theme with the Inter font, rounded corners and one accent colour. */
public final class Theme {
  public static final Color ACCENT = new Color(0x4F46E5);
  public static final Color ACCENT_SOFT = new Color(0xEEF2FF);
  public static final Color ACCENT_HOVER = new Color(0xF5F7FF);
  public static final Color PAGE_BACKGROUND = new Color(0xF4F5F8);
  public static final Color CARD_BACKGROUND = Color.WHITE;
  public static final Color CARD_BORDER = new Color(0xE6E8EE);
  public static final Color TEXT = new Color(0x111827);
  public static final Color MUTED_TEXT = new Color(0x6B7280);
  public static final Color FAINT_TEXT = new Color(0x9CA3AF);
  public static final Color DANGER = new Color(0xDC2626);
  public static final int CARD_ARC = 18;
  public static final int ROW_ARC = 12;

  private Theme() {
  }

  public static boolean isMac() {
    return System.getProperty("os.name", "").toLowerCase().contains("mac");
  }

  public static void install() {
    FlatInterFont.install();
    FlatLaf.setPreferredFontFamily(FlatInterFont.FAMILY);
    FlatLaf.setPreferredLightFontFamily(FlatInterFont.FAMILY_LIGHT);
    FlatLaf.setPreferredSemiboldFontFamily(FlatInterFont.FAMILY_SEMIBOLD);
    FlatLaf.setGlobalExtraDefaults(Map.of(
        "@accentColor", "#4F46E5",
        "@background", "#F4F5F8"));
    FlatLightLaf.setup();

    UIManager.put("defaultFont", UIManager.getFont("defaultFont").deriveFont(Font.PLAIN, 13f));
    UIManager.put("Component.arc", 12);
    UIManager.put("Button.arc", 12);
    UIManager.put("TextComponent.arc", 10);
    UIManager.put("Component.focusWidth", 1);
    UIManager.put("Component.innerFocusWidth", 0);
    UIManager.put("Button.margin", new java.awt.Insets(6, 14, 6, 14));
    UIManager.put("ScrollBar.thumbArc", 999);
    UIManager.put("ScrollBar.thumbInsets", new java.awt.Insets(2, 2, 2, 2));
    UIManager.put("ScrollBar.width", 10);
    UIManager.put("ScrollBar.track", CARD_BACKGROUND);
    UIManager.put("ScrollPane.border", javax.swing.BorderFactory.createEmptyBorder());
    UIManager.put("Table.showHorizontalLines", false);
    UIManager.put("Table.showVerticalLines", false);
    UIManager.put("Table.intercellSpacing", new java.awt.Dimension(0, 0));
    UIManager.put("Table.background", CARD_BACKGROUND);
    UIManager.put("Table.dropLineColor", ACCENT);
    UIManager.put("Table.dropLineShortColor", ACCENT);
    UIManager.put("OptionPane.buttonAreaBorder", javax.swing.BorderFactory.createEmptyBorder(12, 0, 0, 0));
  }

  /** Inter at a size, regular or semibold. */
  public static Font font(float size, boolean semibold) {
    String family = semibold ? FlatInterFont.FAMILY_SEMIBOLD : FlatInterFont.FAMILY;
    return new Font(family, Font.PLAIN, 1).deriveFont(size);
  }

  /** The style of the main button: filled with the accent colour, white words. */
  public static String primaryButtonStyle() {
    return "background:#4F46E5; foreground:#FFFFFF; hoverBackground:#4338CA; pressedBackground:#3730A3;"
        + " borderWidth:0; focusWidth:0; innerFocusWidth:0; arc:12; margin:10,22,10,22;"
        + " disabledBackground:#C7D2FE; disabledText:#FFFFFF";
  }

  /** A quiet button: no border, a light fill on hover. */
  public static String quietButtonStyle() {
    return "borderWidth:0; focusWidth:0; innerFocusWidth:0; arc:10; margin:6,12,6,12;"
        + " background:#FFFFFF; hoverBackground:#F3F4F6; pressedBackground:#E5E7EB;"
        + " foreground:#374151; disabledText:#C0C4CC; disabledBackground:#FFFFFF";
  }

  /** A soft accent button for adding files. */
  public static String softAccentButtonStyle() {
    return "borderWidth:0; focusWidth:0; innerFocusWidth:0; arc:10; margin:6,14,6,14;"
        + " background:#EEF2FF; hoverBackground:#E0E7FF; pressedBackground:#C7D2FE; foreground:#4338CA";
  }
}
