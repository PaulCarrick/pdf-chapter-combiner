package io.github.paulcarrick.pdfchaptercombiner;

import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JComponent;
import javax.swing.JTable;
import javax.swing.TransferHandler;

/** Drag rows to reorder them, or drop PDF or zip files from the Finder or Explorer onto the list. */
public final class ChapterTransferHandler extends TransferHandler {
  private static final DataFlavor ROWS_FLAVOR =
      new DataFlavor(int[].class, "Chapter rows");

  /** Adds dropped files at a row; the window unpacks zip files and reports problems. */
  public interface FileAdder {
    void addFiles(int row, List<Path> files);
  }

  private final JTable table;
  private final ChapterTableModel model;
  private final FileAdder fileAdder;

  public ChapterTransferHandler(JTable table, ChapterTableModel model, FileAdder fileAdder) {
    this.table = table;
    this.model = model;
    this.fileAdder = fileAdder;
  }

  @Override
  public int getSourceActions(JComponent component) {
    return MOVE;
  }

  @Override
  protected Transferable createTransferable(JComponent component) {
    int[] rows = table.getSelectedRows();
    return new Transferable() {
      @Override
      public DataFlavor[] getTransferDataFlavors() {
        return new DataFlavor[] {ROWS_FLAVOR};
      }

      @Override
      public boolean isDataFlavorSupported(DataFlavor flavor) {
        return ROWS_FLAVOR.equals(flavor);
      }

      @Override
      public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException {
        if (!isDataFlavorSupported(flavor)) {
          throw new UnsupportedFlavorException(flavor);
        }
        return rows;
      }
    };
  }

  @Override
  public boolean canImport(TransferSupport support) {
    return support.isDrop()
        && (support.isDataFlavorSupported(ROWS_FLAVOR)
            || support.isDataFlavorSupported(DataFlavor.javaFileListFlavor));
  }

  @Override
  public boolean importData(TransferSupport support) {
    if (!canImport(support)) {
      return false;
    }
    int target = dropRow(support);
    try {
      if (support.isDataFlavorSupported(ROWS_FLAVOR)) {
        int[] rows = (int[]) support.getTransferable().getTransferData(ROWS_FLAVOR);
        int first = model.move(rows, target);
        table.getSelectionModel().setSelectionInterval(first, first + rows.length - 1);
        return true;
      }
      @SuppressWarnings("unchecked")
      List<File> files = (List<File>) support.getTransferable().getTransferData(DataFlavor.javaFileListFlavor);
      List<Path> usableFiles = usableFilesOnly(files);
      if (usableFiles.isEmpty()) {
        return false;
      }
      fileAdder.addFiles(target, usableFiles);
      return true;
    } catch (UnsupportedFlavorException | IOException problem) {
      return false;
    }
  }

  private int dropRow(TransferSupport support) {
    if (support.getDropLocation() instanceof JTable.DropLocation location && location.getRow() >= 0) {
      return location.getRow();
    }
    return model.getRowCount();
  }

  /** The PDF and zip files among the files, in their order. */
  static List<Path> usableFilesOnly(List<File> files) {
    List<Path> usableFiles = new ArrayList<>();
    for (File file : files) {
      Path path = file.toPath();
      if (file.isFile() && (ChapterSources.isPdf(path) || ChapterSources.isZip(path))) {
        usableFiles.add(path);
      }
    }
    return usableFiles;
  }
}
