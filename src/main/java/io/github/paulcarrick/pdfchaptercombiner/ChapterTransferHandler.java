package io.github.paulcarrick.pdfchaptercombiner;

import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.swing.JComponent;
import javax.swing.JTable;
import javax.swing.TransferHandler;

/** Drag rows to reorder them, or drop PDF files from the Finder or Explorer onto the list. */
public final class ChapterTransferHandler extends TransferHandler {
  private static final DataFlavor ROWS_FLAVOR =
      new DataFlavor(int[].class, "Chapter rows");

  private final JTable table;
  private final ChapterTableModel model;

  public ChapterTransferHandler(JTable table, ChapterTableModel model) {
    this.table = table;
    this.model = model;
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
      List<Path> pdfFiles = pdfFilesOnly(files);
      if (pdfFiles.isEmpty()) {
        return false;
      }
      model.addFiles(target, pdfFiles);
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

  static List<Path> pdfFilesOnly(List<File> files) {
    List<Path> pdfFiles = new ArrayList<>();
    for (File file : files) {
      if (file.isFile() && file.getName().toLowerCase(Locale.ROOT).endsWith(".pdf")) {
        pdfFiles.add(file.toPath());
      }
    }
    return pdfFiles;
  }
}
