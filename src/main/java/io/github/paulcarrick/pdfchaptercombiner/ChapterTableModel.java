package io.github.paulcarrick.pdfchaptercombiner;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.swing.table.AbstractTableModel;

/** The chapters in their order: number, title (editable) and file. */
public final class ChapterTableModel extends AbstractTableModel {
  public static final int NUMBER_COLUMN = 0;
  public static final int TITLE_COLUMN = 1;
  public static final int FILE_COLUMN = 2;
  private static final String[] COLUMN_NAMES = {"#", "Chapter title", "File"};

  private final List<Chapter> chapters = new ArrayList<>();

  public List<Chapter> chapters() {
    return List.copyOf(chapters);
  }

  public void addFiles(int index, List<Path> files) {
    int insertAt = Math.max(0, Math.min(index, chapters.size()));
    List<Chapter> added = new ArrayList<>();
    for (Path file : files) {
      added.add(Chapter.fromFile(file));
    }
    if (added.isEmpty()) {
      return;
    }
    chapters.addAll(insertAt, added);
    fireTableDataChanged();
  }

  public void remove(int[] rows) {
    for (int position = rows.length - 1; position >= 0; position--) {
      chapters.remove(rows[position]);
    }
    fireTableDataChanged();
  }

  /** Moves the rows (in increasing order) so the first lands at target; returns its new index. */
  public int move(int[] rows, int target) {
    List<Chapter> moving = new ArrayList<>();
    int insertAt = target;
    for (int position = rows.length - 1; position >= 0; position--) {
      int row = rows[position];
      moving.add(0, chapters.remove(row));
      if (row < insertAt) {
        insertAt--;
      }
    }
    insertAt = Math.max(0, Math.min(insertAt, chapters.size()));
    chapters.addAll(insertAt, moving);
    fireTableDataChanged();
    return insertAt;
  }

  @Override
  public int getRowCount() {
    return chapters.size();
  }

  @Override
  public int getColumnCount() {
    return COLUMN_NAMES.length;
  }

  @Override
  public String getColumnName(int column) {
    return COLUMN_NAMES[column];
  }

  @Override
  public Class<?> getColumnClass(int column) {
    return column == NUMBER_COLUMN ? Integer.class : String.class;
  }

  @Override
  public boolean isCellEditable(int row, int column) {
    return column == TITLE_COLUMN;
  }

  @Override
  public Object getValueAt(int row, int column) {
    Chapter chapter = chapters.get(row);
    return switch (column) {
      case NUMBER_COLUMN -> row + 1;
      case TITLE_COLUMN -> chapter.title();
      default -> chapter.file().getFileName().toString();
    };
  }

  @Override
  public void setValueAt(Object value, int row, int column) {
    if (column != TITLE_COLUMN) {
      return;
    }
    Chapter chapter = chapters.get(row);
    String title = value == null ? "" : value.toString().strip();
    chapters.set(row, new Chapter(chapter.file(), title.isEmpty() ? chapter.title() : title));
    fireTableCellUpdated(row, column);
  }

  public Path fileAt(int row) {
    return chapters.get(row).file();
  }
}
