package io.github.paulcarrick.pdfchaptercombiner;

import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.FlowLayout;
import java.awt.event.KeyEvent;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.prefs.Preferences;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.DropMode;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SwingWorker;
import javax.swing.filechooser.FileNameExtensionFilter;

/** The main window: the list of chapters and the buttons around it. */
public final class CombinerWindow extends JFrame {
  private static final String LAST_FOLDER = "lastFolder";

  private final Preferences preferences = Preferences.userNodeForPackage(CombinerWindow.class);
  private final ChapterTableModel model = new ChapterTableModel();
  private final JTable table = new JTable(model);
  private final JButton addButton = new JButton("Add files…");
  private final JButton removeButton = new JButton("Remove");
  private final JButton upButton = new JButton("Move up");
  private final JButton downButton = new JButton("Move down");
  private final JButton combineButton = new JButton("Combine and save…");
  private Path unpackFolder;
  private final JLabel statusLabel = new JLabel("Add PDF or zip files, put them in order, then combine them.");

  public CombinerWindow() {
    super("PDF Chapter Combiner");
    setDefaultCloseOperation(EXIT_ON_CLOSE);

    table.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
    table.setDragEnabled(true);
    table.setDropMode(DropMode.INSERT_ROWS);
    table.setFillsViewportHeight(true);
    table.setRowHeight(table.getRowHeight() + 6);
    table.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
    ChapterTransferHandler transferHandler = new ChapterTransferHandler(table, model, this::addFiles);
    table.setTransferHandler(transferHandler);
    table.getColumnModel().getColumn(ChapterTableModel.NUMBER_COLUMN).setMaxWidth(50);
    table.getColumnModel().getColumn(ChapterTableModel.TITLE_COLUMN).setPreferredWidth(380);
    table.getColumnModel().getColumn(ChapterTableModel.FILE_COLUMN).setPreferredWidth(260);
    table.getSelectionModel().addListSelectionListener(event -> updateButtons());
    model.addTableModelListener(event -> updateButtons());
    table.getInputMap(JComponent.WHEN_FOCUSED)
        .put(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), "removeChapters");
    table.getInputMap(JComponent.WHEN_FOCUSED)
        .put(KeyStroke.getKeyStroke(KeyEvent.VK_BACK_SPACE, 0), "removeChapters");
    table.getActionMap().put("removeChapters", new AbstractAction() {
      @Override
      public void actionPerformed(java.awt.event.ActionEvent event) {
        removeSelected();
      }
    });

    JScrollPane scrollPane = new JScrollPane(table);
    scrollPane.setTransferHandler(transferHandler);

    addButton.addActionListener(event -> chooseFiles());
    removeButton.addActionListener(event -> removeSelected());
    upButton.addActionListener(event -> moveSelected(-1));
    downButton.addActionListener(event -> moveSelected(1));
    combineButton.addActionListener(event -> combine());

    JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT));
    buttons.add(addButton);
    buttons.add(removeButton);
    buttons.add(upButton);
    buttons.add(downButton);

    JPanel bottom = new JPanel(new BorderLayout());
    bottom.setBorder(BorderFactory.createEmptyBorder(4, 8, 8, 8));
    bottom.add(statusLabel, BorderLayout.CENTER);
    bottom.add(combineButton, BorderLayout.EAST);

    JLabel hint = new JLabel("Drag rows to reorder them or drop PDF or zip files here. "
        + "Double-click a title to change it.");
    hint.setBorder(BorderFactory.createEmptyBorder(8, 8, 0, 8));

    JPanel center = new JPanel(new BorderLayout());
    center.setBorder(BorderFactory.createEmptyBorder(4, 8, 0, 8));
    center.add(scrollPane, BorderLayout.CENTER);

    JPanel top = new JPanel(new BorderLayout());
    top.add(hint, BorderLayout.NORTH);
    top.add(buttons, BorderLayout.SOUTH);

    getContentPane().add(top, BorderLayout.NORTH);
    getContentPane().add(center, BorderLayout.CENTER);
    getContentPane().add(bottom, BorderLayout.SOUTH);
    getRootPane().setDefaultButton(combineButton);
    setSize(820, 520);
    setLocationRelativeTo(null);
    updateButtons();
  }

  private void updateButtons() {
    int[] rows = table.getSelectedRows();
    boolean hasSelection = rows.length > 0;
    removeButton.setEnabled(hasSelection);
    upButton.setEnabled(hasSelection && rows[0] > 0);
    downButton.setEnabled(hasSelection && rows[rows.length - 1] < model.getRowCount() - 1);
    combineButton.setEnabled(model.getRowCount() > 0);
  }

  private File lastFolder() {
    String folder = preferences.get(LAST_FOLDER, System.getProperty("user.home"));
    File file = new File(folder);
    return file.isDirectory() ? file : new File(System.getProperty("user.home"));
  }

  private void rememberFolder(File folder) {
    if (folder != null) {
      preferences.put(LAST_FOLDER, folder.getAbsolutePath());
    }
  }

  private void chooseFiles() {
    JFileChooser chooser = new JFileChooser(lastFolder());
    chooser.setDialogTitle("Add PDF or zip files");
    chooser.setMultiSelectionEnabled(true);
    chooser.setFileFilter(new FileNameExtensionFilter("PDF and zip files", "pdf", "zip"));
    if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
      return;
    }
    File[] chosen = chooser.getSelectedFiles();
    rememberFolder(chooser.getCurrentDirectory());
    addFiles(model.getRowCount(), ChapterTransferHandler.usableFilesOnly(List.of(chosen)));
  }

  /** Adds the files at a row, unpacking zip files; a zip that cannot be used is reported and skipped. */
  private void addFiles(int row, List<Path> files) {
    List<Chapter> added = new ArrayList<>();
    List<String> problems = new ArrayList<>();
    for (Path file : files) {
      try {
        added.addAll(ChapterSources.chaptersOf(List.of(file), unpackFolder()));
      } catch (IOException problem) {
        problems.add(problem.getMessage());
      }
    }
    int insertAt = Math.max(0, Math.min(row, model.getRowCount()));
    model.addChapters(insertAt, added);
    if (!added.isEmpty()) {
      table.getSelectionModel().setSelectionInterval(insertAt, insertAt + added.size() - 1);
    }
    statusLabel.setText(model.getRowCount() + " chapters.");
    if (!problems.isEmpty()) {
      JOptionPane.showMessageDialog(this, String.join("\n", problems), "Some files were not added",
          JOptionPane.WARNING_MESSAGE);
    }
  }

  /** A folder for unpacked zip files, deleted when the app closes. */
  private Path unpackFolder() throws IOException {
    if (unpackFolder == null) {
      unpackFolder = Files.createTempDirectory("pdf-chapter-combiner-");
      Path folder = unpackFolder;
      Runtime.getRuntime().addShutdownHook(new Thread(() -> ChapterSources.deleteFolder(folder)));
    }
    return unpackFolder;
  }

  private void stopEditing() {
    if (table.isEditing()) {
      table.getCellEditor().stopCellEditing();
    }
  }

  private void removeSelected() {
    stopEditing();
    int[] rows = table.getSelectedRows();
    if (rows.length == 0) {
      return;
    }
    model.remove(rows);
    int next = Math.min(rows[0], model.getRowCount() - 1);
    if (next >= 0) {
      table.getSelectionModel().setSelectionInterval(next, next);
    }
    statusLabel.setText(model.getRowCount() + " chapters.");
  }

  private void moveSelected(int step) {
    stopEditing();
    int[] rows = table.getSelectedRows();
    if (rows.length == 0) {
      return;
    }
    int target = step < 0 ? rows[0] - 1 : rows[rows.length - 1] + 2;
    if (target < 0 || target > model.getRowCount()) {
      return;
    }
    int first = model.move(rows, target);
    table.getSelectionModel().setSelectionInterval(first, first + rows.length - 1);
    table.scrollRectToVisible(table.getCellRect(first, 0, true));
  }

  private void combine() {
    stopEditing();
    List<Chapter> chapters = model.chapters();
    if (chapters.isEmpty()) {
      return;
    }
    JFileChooser chooser = new JFileChooser(lastFolder());
    chooser.setDialogTitle("Save the combined PDF");
    chooser.setFileFilter(new FileNameExtensionFilter("PDF files", "pdf"));
    chooser.setSelectedFile(new File(lastFolder(), "Combined.pdf"));
    if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
      return;
    }
    File chosen = chooser.getSelectedFile();
    if (!chosen.getName().toLowerCase().endsWith(".pdf")) {
      chosen = new File(chosen.getParentFile(), chosen.getName() + ".pdf");
    }
    Path output = chosen.toPath().toAbsolutePath();
    for (Chapter chapter : chapters) {
      boolean replacesAPart = chapter.parts().stream()
          .anyMatch(part -> part.file().toAbsolutePath().normalize().equals(output.normalize()));
      if (replacesAPart) {
        JOptionPane.showMessageDialog(this,
            "The combined file cannot replace one of the files being combined.\nChoose another name.",
            "Choose another name", JOptionPane.WARNING_MESSAGE);
        return;
      }
    }
    if (Files.exists(output) && JOptionPane.showConfirmDialog(this,
        output.getFileName() + " already exists. Replace it?", "Replace the file?",
        JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
      return;
    }
    rememberFolder(chosen.getParentFile());
    runCombine(new ArrayList<>(chapters), output);
  }

  private void runCombine(List<Chapter> chapters, Path output) {
    setWorking(true);
    statusLabel.setText("Combining " + chapters.size() + " files…");
    new SwingWorker<Void, Void>() {
      @Override
      protected Void doInBackground() throws Exception {
        PdfChapterCombiner.combine(chapters, output);
        return null;
      }

      @Override
      protected void done() {
        setWorking(false);
        try {
          get();
          statusLabel.setText("Saved " + output.getFileName() + " with " + chapters.size() + " chapters.");
        } catch (Exception problem) {
          Throwable cause = problem.getCause() != null ? problem.getCause() : problem;
          statusLabel.setText("Not saved.");
          JOptionPane.showMessageDialog(CombinerWindow.this,
              "The PDF could not be made:\n" + cause.getMessage(), "Not saved",
              JOptionPane.ERROR_MESSAGE);
        }
      }
    }.execute();
  }

  private void setWorking(boolean working) {
    setCursor(working ? Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR) : Cursor.getDefaultCursor());
    table.setEnabled(!working);
    addButton.setEnabled(!working);
    if (working) {
      removeButton.setEnabled(false);
      upButton.setEnabled(false);
      downButton.setEnabled(false);
      combineButton.setEnabled(false);
    } else {
      updateButtons();
    }
  }
}
