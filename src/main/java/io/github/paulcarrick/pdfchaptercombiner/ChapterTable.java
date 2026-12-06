package io.github.paulcarrick.pdfchaptercombiner;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import javax.swing.DefaultCellEditor;
import javax.swing.JComponent;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumn;

/**
 * The list of chapters drawn as rows of soft cards: a numbered badge, the title and, under it,
 * where it came from. Only the title column is shown; the number and file are drawn in it.
 * With no chapters it shows a dashed drop area.
 */
public final class ChapterTable extends JTable {
  static final int ROW_HEIGHT = 58;
  private static final int ROW_GAP = 4;
  private static final int SIDE_GAP = 6;
  private static final int BADGE_SIZE = 30;
  private static final int TEXT_LEFT = SIDE_GAP + 14 + BADGE_SIZE + 14;
  /** Width of the area at the right of a row holding the pencil that starts renaming. */
  private static final int PENCIL_AREA = 48;

  private final ChapterTableModel chapterModel;
  private int hoverRow = -1;

  public ChapterTable(ChapterTableModel chapterModel) {
    super(chapterModel);
    this.chapterModel = chapterModel;
    setRowHeight(ROW_HEIGHT);
    setShowGrid(false);
    setTableHeader(null);
    setOpaque(true);
    setBackground(Theme.CARD_BACKGROUND);
    setFillsViewportHeight(true);
    setSelectionBackground(Theme.CARD_BACKGROUND);
    setFocusable(true);
    putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);

    // Show only the title column; it draws the number and the file as well.
    TableColumn fileColumn = getColumnModel().getColumn(ChapterTableModel.FILE_COLUMN);
    TableColumn numberColumn = getColumnModel().getColumn(ChapterTableModel.NUMBER_COLUMN);
    removeColumn(fileColumn);
    removeColumn(numberColumn);

    TableColumn titleColumn = getColumnModel().getColumn(0);
    titleColumn.setCellRenderer(new RowRenderer());
    titleColumn.setCellEditor(titleEditor());

    MouseAdapter hoverTracker = new MouseAdapter() {
      @Override
      public void mouseMoved(MouseEvent event) {
        setHoverRow(rowAtPoint(event.getPoint()));
      }

      @Override
      public void mouseExited(MouseEvent event) {
        setHoverRow(-1);
      }

      @Override
      public void mouseClicked(MouseEvent event) {
        int row = rowAtPoint(event.getPoint());
        if (row >= 0 && event.getClickCount() == 1 && event.getX() >= getWidth() - PENCIL_AREA) {
          startRenaming(row);
        }
      }
    };
    addMouseMotionListener(hoverTracker);
    addMouseListener(hoverTracker);
  }

  /** Opens the title of the row for typing a new one. */
  public void startRenaming(int row) {
    if (row < 0 || row >= getRowCount()) {
      return;
    }
    getSelectionModel().setSelectionInterval(row, row);
    scrollRectToVisible(getCellRect(row, 0, true));
    if (editCellAt(row, 0)) {
      Component editor = getEditorComponent();
      if (editor instanceof JComponent wrapper && wrapper.getComponentCount() > 0
          && wrapper.getComponent(0) instanceof JTextField field) {
        field.requestFocusInWindow();
        field.selectAll();
      }
    }
  }

  private void setHoverRow(int row) {
    if (row != hoverRow) {
      hoverRow = row;
      repaint();
    }
  }

  private DefaultCellEditor titleEditor() {
    JTextField field = new JTextField();
    field.setFont(Theme.font(14f, true));
    field.setForeground(Theme.TEXT);
    field.putClientProperty("FlatLaf.style", "arc:8; focusWidth:0; borderColor:#4F46E5; focusedBorderColor:#4F46E5");
    DefaultCellEditor editor = new DefaultCellEditor(field) {
      @Override
      public Component getTableCellEditorComponent(JTable table, Object value, boolean isSelected,
          int row, int column) {
        Component component = super.getTableCellEditorComponent(table, value, isSelected, row, column);
        JComponent wrapper = new JComponent() {
        };
        wrapper.setLayout(null);
        wrapper.add(component);
        int fieldHeight = 30;
        wrapper.addComponentListener(new java.awt.event.ComponentAdapter() {
          @Override
          public void componentResized(java.awt.event.ComponentEvent event) {
            component.setBounds(TEXT_LEFT - 8, (wrapper.getHeight() - fieldHeight) / 2,
                wrapper.getWidth() - TEXT_LEFT - 8, fieldHeight);
          }
        });
        java.awt.EventQueue.invokeLater(component::requestFocusInWindow);
        return wrapper;
      }
    };
    editor.setClickCountToStart(2);
    return editor;
  }

  @Override
  protected void paintComponent(Graphics graphics) {
    super.paintComponent(graphics);
    if (chapterModel.getRowCount() > 0) {
      return;
    }
    Graphics2D painter = (Graphics2D) graphics.create();
    painter.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    painter.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    int margin = 12;
    int width = getWidth() - margin * 2;
    int height = getHeight() - margin * 2;
    painter.setColor(new Color(0xFAFAFC));
    painter.fillRoundRect(margin, margin, width, height, 16, 16);
    painter.setColor(new Color(0xC7CBD6));
    painter.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f,
        new float[] {6f, 6f}, 0f));
    painter.draw(new RoundRectangle2D.Float(margin, margin, width, height, 16, 16));

    int centerX = getWidth() / 2;
    int centerY = getHeight() / 2;
    Icons.drawDocumentStack(painter, centerX - 22, centerY - 70, 44, Theme.ACCENT, Theme.ACCENT_SOFT);
    drawCentered(painter, "Drop PDF or zip files here", Theme.font(16f, true), Theme.TEXT, centerY + 8);
    drawCentered(painter, "or use Add files. Each file becomes a chapter of the combined PDF.",
        Theme.font(13f, false), Theme.MUTED_TEXT, centerY + 32);
    painter.dispose();
  }

  private void drawCentered(Graphics2D painter, String text, java.awt.Font font, Color color, int baseline) {
    painter.setFont(font);
    painter.setColor(color);
    int width = painter.getFontMetrics().stringWidth(text);
    painter.drawString(text, (getWidth() - width) / 2, baseline);
  }

  /** One row: a rounded card (tinted when hovered or chosen), a number badge, the title and the source. */
  private final class RowRenderer extends JComponent implements TableCellRenderer {
    private int row;
    private boolean isSelected;
    private Chapter chapter;

    @Override
    public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
        boolean hasFocus, int row, int column) {
      this.row = row;
      this.isSelected = isSelected;
      this.chapter = chapterModel.chapterAt(row);
      return this;
    }

    @Override
    protected void paintComponent(Graphics graphics) {
      Graphics2D painter = (Graphics2D) graphics.create();
      painter.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      painter.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
      painter.setColor(Theme.CARD_BACKGROUND);
      painter.fillRect(0, 0, getWidth(), getHeight());

      int top = ROW_GAP / 2;
      int height = getHeight() - ROW_GAP;
      int width = getWidth() - SIDE_GAP * 2;
      if (isSelected) {
        painter.setColor(Theme.ACCENT_SOFT);
        painter.fillRoundRect(SIDE_GAP, top, width, height, Theme.ROW_ARC, Theme.ROW_ARC);
        painter.setColor(new Color(0xC7D2FE));
        painter.drawRoundRect(SIDE_GAP, top, width - 1, height - 1, Theme.ROW_ARC, Theme.ROW_ARC);
      } else if (row == hoverRow) {
        painter.setColor(new Color(0xF6F7F9));
        painter.fillRoundRect(SIDE_GAP, top, width, height, Theme.ROW_ARC, Theme.ROW_ARC);
      }

      int badgeX = SIDE_GAP + 14;
      int badgeY = (getHeight() - BADGE_SIZE) / 2;
      painter.setColor(isSelected ? Theme.ACCENT : new Color(0xF1F2F6));
      painter.fillRoundRect(badgeX, badgeY, BADGE_SIZE, BADGE_SIZE, 10, 10);
      painter.setFont(Theme.font(12.5f, true));
      painter.setColor(isSelected ? Color.WHITE : Theme.MUTED_TEXT);
      String number = String.valueOf(row + 1);
      var badgeMetrics = painter.getFontMetrics();
      painter.drawString(number, badgeX + (BADGE_SIZE - badgeMetrics.stringWidth(number)) / 2,
          badgeY + (BADGE_SIZE + badgeMetrics.getAscent() - badgeMetrics.getDescent()) / 2);

      int textWidth = getWidth() - TEXT_LEFT - PENCIL_AREA;
      if (isSelected || row == hoverRow) {
        drawPencil(painter, getWidth() - SIDE_GAP - 32, getHeight() / 2 - 8, isSelected ? Theme.ACCENT : Theme.MUTED_TEXT);
      }
      painter.setFont(Theme.font(14f, true));
      painter.setColor(Theme.TEXT);
      painter.drawString(fit(painter, chapter.title(), textWidth), TEXT_LEFT, getHeight() / 2 - 2);

      painter.setFont(Theme.font(12f, false));
      painter.setColor(Theme.MUTED_TEXT);
      String source = chapter.parts().size() > 1
          ? chapter.sourceName() + "  ·  " + chapter.parts().size() + " PDFs: " + partTitles()
          : chapter.sourceName();
      painter.drawString(fit(painter, source, textWidth), TEXT_LEFT, getHeight() / 2 + 15);
      painter.dispose();
    }

    /** A small pencil, 16 pixels square, pointing down to the left. */
    private void drawPencil(Graphics2D painter, int x, int y, Color color) {
      Graphics2D drawing = (Graphics2D) painter.create();
      drawing.translate(x + 8, y + 8);
      drawing.rotate(Math.toRadians(45));
      drawing.setColor(color);
      drawing.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
      drawing.drawRoundRect(-3, -8, 6, 12, 2, 2);
      drawing.drawLine(-3, -5, 3, -5);
      java.awt.geom.Path2D tip = new java.awt.geom.Path2D.Float();
      tip.moveTo(-3, 4);
      tip.lineTo(0, 8);
      tip.lineTo(3, 4);
      drawing.draw(tip);
      drawing.dispose();
    }

    private String partTitles() {
      return String.join(", ", chapter.parts().stream().map(ChapterPart::title).toList());
    }

    private String fit(Graphics2D painter, String text, int width) {
      var metrics = painter.getFontMetrics();
      if (metrics.stringWidth(text) <= width) {
        return text;
      }
      String ellipsis = "…";
      int end = text.length();
      while (end > 0 && metrics.stringWidth(text.substring(0, end) + ellipsis) > width) {
        end--;
      }
      return text.substring(0, end) + ellipsis;
    }

    @Override
    public Insets getInsets() {
      return new Insets(0, 0, 0, 0);
    }
  }
}
