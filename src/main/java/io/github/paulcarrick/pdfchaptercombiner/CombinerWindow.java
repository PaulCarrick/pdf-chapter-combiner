package io.github.paulcarrick.pdfchaptercombiner;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FileDialog;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.KeyEvent;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.prefs.Preferences;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DropMode;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SwingWorker;
import javax.swing.filechooser.FileNameExtensionFilter;

/** The main window: a header, a card holding the list of chapters, and the button that combines them. */
public final class CombinerWindow extends JFrame {
  private static final String LAST_FOLDER = "lastFolder";
  private static final String MAKE_SEARCHABLE = "makeSearchable";
  private static final String STYLE = "FlatLaf.style";

  private final Preferences preferences = Preferences.userNodeForPackage(CombinerWindow.class);
  private final ChapterTableModel model = new ChapterTableModel();
  private final ChapterTable table = new ChapterTable(model);
  private final JButton addButton = new JButton("+  Add files");
  private final JButton removeButton = new JButton("Remove");
  private final JButton renameButton = new JButton("Rename");
  private final JButton upButton = new JButton("↑  Up");
  private final JButton downButton = new JButton("↓  Down");
  private final JButton combineButton = new JButton("Combine and save…");
  private final JLabel countLabel = new CountPill();
  private final JLabel statusLabel = new JLabel();
  private final TextRecognizer recognizer = TextRecognizers.find().orElse(null);
  private final JCheckBox searchableBox = new JCheckBox("Make scanned pages searchable");
  private Path unpackFolder;

  public CombinerWindow() {
    super("PDF Chapter Combiner");
    setDefaultCloseOperation(EXIT_ON_CLOSE);
    setMinimumSize(new Dimension(640, 480));

    boolean isMac = Theme.isMac();
    if (isMac) {
      // Let the page run up under the title bar, like a modern Mac app.
      getRootPane().putClientProperty("apple.awt.fullWindowContent", true);
      getRootPane().putClientProperty("apple.awt.transparentTitleBar", true);
      getRootPane().putClientProperty("apple.awt.windowTitleVisible", false);
    }

    table.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
    table.setDragEnabled(true);
    table.setDropMode(DropMode.INSERT_ROWS);
    ChapterTransferHandler transferHandler = new ChapterTransferHandler(table, model, this::addFiles);
    table.setTransferHandler(transferHandler);
    table.getSelectionModel().addListSelectionListener(event -> updateButtons());
    model.addTableModelListener(event -> updateButtons());
    table.getInputMap(JComponent.WHEN_FOCUSED)
        .put(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), "removeChapters");
    table.getInputMap(JComponent.WHEN_FOCUSED)
        .put(KeyStroke.getKeyStroke(KeyEvent.VK_BACK_SPACE, 0), "removeChapters");
    table.getInputMap(JComponent.WHEN_FOCUSED)
        .put(KeyStroke.getKeyStroke(KeyEvent.VK_F2, 0), "renameChapter");
    table.getInputMap(JComponent.WHEN_FOCUSED)
        .put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "renameChapter");
    table.getActionMap().put("renameChapter", new AbstractAction() {
      @Override
      public void actionPerformed(java.awt.event.ActionEvent event) {
        table.startRenaming(table.getSelectedRow());
      }
    });
    table.getActionMap().put("removeChapters", new AbstractAction() {
      @Override
      public void actionPerformed(java.awt.event.ActionEvent event) {
        removeSelected();
      }
    });

    JScrollPane scrollPane = new JScrollPane(table);
    scrollPane.setBorder(BorderFactory.createEmptyBorder());
    scrollPane.getViewport().setBackground(Theme.CARD_BACKGROUND);
    scrollPane.setTransferHandler(transferHandler);

    addButton.putClientProperty(STYLE, Theme.softAccentButtonStyle());
    for (JButton quietButton : List.of(renameButton, upButton, downButton, removeButton)) {
      quietButton.putClientProperty(STYLE, Theme.quietButtonStyle());
    }
    removeButton.putClientProperty(STYLE, Theme.quietButtonStyle() + "; foreground:#DC2626");
    combineButton.putClientProperty(STYLE, Theme.primaryButtonStyle());
    combineButton.setFont(Theme.font(14f, true));
    for (JButton button : List.of(addButton, renameButton, upButton, downButton, removeButton)) {
      button.setFont(Theme.font(13f, true));
      button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }
    combineButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    renameButton.setToolTipText("Change the chosen chapter's title (Enter or F2; or click the pencil on a row)");
    upButton.setToolTipText("Move the chosen chapters up");
    downButton.setToolTipText("Move the chosen chapters down");
    removeButton.setToolTipText("Take the chosen chapters out of the list (Delete)");

    addButton.addActionListener(event -> chooseFiles());
    removeButton.addActionListener(event -> removeSelected());
    renameButton.addActionListener(event -> table.startRenaming(table.getSelectedRow()));
    upButton.addActionListener(event -> moveSelected(-1));
    downButton.addActionListener(event -> moveSelected(1));
    combineButton.addActionListener(event -> combine());

    // Help: the button at the top right, F1 anywhere, and on a Mac the Help menu (Command-?).
    getRootPane().registerKeyboardAction(event -> openHelp(),
        KeyStroke.getKeyStroke(KeyEvent.VK_F1, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
    if (isMac) {
      javax.swing.JMenuBar menuBar = new javax.swing.JMenuBar();
      javax.swing.JMenu helpMenu = new javax.swing.JMenu("Help");
      javax.swing.JMenuItem helpItem = new javax.swing.JMenuItem("PDF Chapter Combiner Help");
      helpItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_SLASH,
          java.awt.event.InputEvent.META_DOWN_MASK | java.awt.event.InputEvent.SHIFT_DOWN_MASK));
      helpItem.addActionListener(event -> openHelp());
      helpMenu.add(helpItem);
      menuBar.add(helpMenu);
      setJMenuBar(menuBar);
    }

    JPanel page = new JPanel(new BorderLayout(0, 14));
    page.setBackground(Theme.PAGE_BACKGROUND);
    page.setBorder(BorderFactory.createEmptyBorder(isMac ? 40 : 22, 26, 22, 26));
    page.add(header(), BorderLayout.NORTH);
    page.add(chapterCard(scrollPane), BorderLayout.CENTER);
    page.add(footer(), BorderLayout.SOUTH);
    setContentPane(page);

    addWindowListener(new java.awt.event.WindowAdapter() {
      @Override
      public void windowOpened(java.awt.event.WindowEvent event) {
        table.requestFocusInWindow();
      }
    });
    setSize(900, 640);
    setLocationRelativeTo(null);
    updateButtons();
  }

  private void openHelp() {
    HelpWindow.open(this, recognizer);
  }

  private JComponent header() {
    JLabel badge = new JLabel(Icons.appBadge(44));

    JLabel title = new JLabel("PDF Chapter Combiner");
    title.setFont(Theme.font(22f, true));
    title.setForeground(Theme.TEXT);
    JLabel subtitle = new JLabel("Combine PDFs into one document, each file a chapter with its own bookmark.");
    subtitle.setFont(Theme.font(13f, false));
    subtitle.setForeground(Theme.MUTED_TEXT);

    JPanel words = new JPanel();
    words.setOpaque(false);
    words.setLayout(new BoxLayout(words, BoxLayout.Y_AXIS));
    words.add(title);
    words.add(Box.createVerticalStrut(2));
    words.add(subtitle);

    JButton helpButton = new JButton("?  Help");
    helpButton.putClientProperty(STYLE, Theme.quietButtonStyle());
    helpButton.setFont(Theme.font(13f, true));
    helpButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    helpButton.setToolTipText("How to use PDF Chapter Combiner (F1)");
    helpButton.addActionListener(event -> openHelp());
    JPanel helpPlace = new JPanel(new java.awt.GridBagLayout());
    helpPlace.setOpaque(false);
    helpPlace.add(helpButton);

    JPanel header = new JPanel(new BorderLayout(14, 0));
    header.setOpaque(false);
    header.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
    header.add(badge, BorderLayout.WEST);
    header.add(words, BorderLayout.CENTER);
    header.add(helpPlace, BorderLayout.EAST);
    return header;
  }

  private JComponent chapterCard(JScrollPane scrollPane) {
    JLabel heading = new JLabel("Chapters");
    heading.setFont(Theme.font(15f, true));
    heading.setForeground(Theme.TEXT);

    JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
    left.setOpaque(false);
    left.add(heading);
    left.add(countLabel);

    JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
    right.setOpaque(false);
    right.add(renameButton);
    right.add(upButton);
    right.add(downButton);
    right.add(removeButton);
    right.add(Box.createHorizontalStrut(6));
    right.add(addButton);

    JPanel toolbar = new JPanel(new BorderLayout());
    toolbar.setOpaque(false);
    toolbar.setBorder(BorderFactory.createEmptyBorder(0, 6, 10, 0));
    toolbar.add(left, BorderLayout.WEST);
    toolbar.add(right, BorderLayout.EAST);

    JLabel hint = new JLabel("Drag to reorder  ·  Rename with the pencil, Enter or a double-click  ·  Drop PDF or zip files anywhere in the list");
    hint.setFont(Theme.font(11.5f, false));
    hint.setForeground(Theme.FAINT_TEXT);
    hint.setBorder(BorderFactory.createEmptyBorder(10, 8, 0, 0));

    CardPanel card = new CardPanel(new BorderLayout(), 16);
    card.add(toolbar, BorderLayout.NORTH);
    card.add(scrollPane, BorderLayout.CENTER);
    card.add(hint, BorderLayout.SOUTH);
    return card;
  }

  private JComponent footer() {
    statusLabel.setFont(Theme.font(13f, false));
    statusLabel.setForeground(Theme.MUTED_TEXT);

    searchableBox.setOpaque(false);
    searchableBox.setFont(Theme.font(13f, true));
    searchableBox.setForeground(Theme.TEXT);
    searchableBox.setFocusPainted(false);
    if (recognizer != null) {
      searchableBox.setSelected(preferences.getBoolean(MAKE_SEARCHABLE, true));
      searchableBox.setText("Make scanned pages searchable (" + recognizer.name() + ")");
      searchableBox.setToolTipText("<html>Pages that are only a picture (a scan) are read for their words,<br>"
          + "which are added as invisible text: the page looks the same,<br>but its words can be searched, selected and copied.</html>");
      searchableBox.addActionListener(event -> preferences.putBoolean(MAKE_SEARCHABLE, searchableBox.isSelected()));
    } else {
      searchableBox.setEnabled(false);
      searchableBox.setText("Make scanned pages searchable (needs Tesseract)");
      searchableBox.setToolTipText("<html>No text recognizer was found. Install Tesseract<br>"
          + "(on a Mac: brew install tesseract), then open the app again.</html>");
    }

    JPanel left = new JPanel();
    left.setOpaque(false);
    left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
    searchableBox.setAlignmentX(LEFT_ALIGNMENT);
    statusLabel.setAlignmentX(LEFT_ALIGNMENT);
    left.add(searchableBox);
    left.add(Box.createVerticalStrut(4));
    left.add(statusLabel);

    JPanel footer = new JPanel(new BorderLayout(16, 0));
    footer.setOpaque(false);
    footer.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
    footer.add(left, BorderLayout.CENTER);
    footer.add(combineButton, BorderLayout.EAST);
    return footer;
  }

  private void updateButtons() {
    int[] rows = table.getSelectedRows();
    boolean hasSelection = rows.length > 0;
    removeButton.setEnabled(hasSelection);
    renameButton.setEnabled(rows.length == 1);
    upButton.setEnabled(hasSelection && rows[0] > 0);
    downButton.setEnabled(hasSelection && rows[rows.length - 1] < model.getRowCount() - 1);
    combineButton.setEnabled(model.getRowCount() > 0);
    int count = model.getRowCount();
    countLabel.setText(String.valueOf(count));
    countLabel.setVisible(count > 0);
    if (count == 0) {
      statusLabel.setText("Add PDF or zip files, put them in order, then combine them.");
    } else {
      int files = model.chapters().stream().mapToInt(chapter -> chapter.parts().size()).sum();
      statusLabel.setText(count + (count == 1 ? " chapter" : " chapters") + " from "
          + files + (files == 1 ? " PDF file." : " PDF files."));
    }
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
    List<File> chosen = new ArrayList<>();
    if (Theme.isMac()) {
      // The Mac's own Open panel.
      FileDialog dialog = new FileDialog(this, "Add PDF or zip files", FileDialog.LOAD);
      dialog.setMultipleMode(true);
      dialog.setDirectory(lastFolder().getAbsolutePath());
      dialog.setFilenameFilter((folder, name) -> isPdfOrZip(name));
      dialog.setVisible(true);
      chosen.addAll(List.of(dialog.getFiles()));
      if (!chosen.isEmpty()) {
        rememberFolder(chosen.get(0).getParentFile());
      }
    } else {
      JFileChooser chooser = new JFileChooser(lastFolder());
      chooser.setDialogTitle("Add PDF or zip files");
      chooser.setMultiSelectionEnabled(true);
      chooser.setFileFilter(new FileNameExtensionFilter("PDF and zip files", "pdf", "zip"));
      if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
        return;
      }
      chosen.addAll(List.of(chooser.getSelectedFiles()));
      rememberFolder(chooser.getCurrentDirectory());
    }
    addFiles(model.getRowCount(), ChapterTransferHandler.usableFilesOnly(chosen));
  }

  private static boolean isPdfOrZip(String name) {
    String lowerCase = name.toLowerCase(Locale.ROOT);
    return lowerCase.endsWith(".pdf") || lowerCase.endsWith(".zip");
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

  /** Where to save, or null when the person cancels. */
  private Path chooseOutput() {
    if (Theme.isMac()) {
      // The Mac's own Save panel, which asks before replacing a file.
      FileDialog dialog = new FileDialog(this, "Save the combined PDF", FileDialog.SAVE);
      dialog.setDirectory(lastFolder().getAbsolutePath());
      dialog.setFile("Combined.pdf");
      dialog.setVisible(true);
      if (dialog.getFile() == null) {
        return null;
      }
      File chosen = new File(dialog.getDirectory(), withPdfExtension(dialog.getFile()));
      rememberFolder(chosen.getParentFile());
      return chosen.toPath().toAbsolutePath();
    }
    JFileChooser chooser = new JFileChooser(lastFolder());
    chooser.setDialogTitle("Save the combined PDF");
    chooser.setFileFilter(new FileNameExtensionFilter("PDF files", "pdf"));
    chooser.setSelectedFile(new File(lastFolder(), "Combined.pdf"));
    if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
      return null;
    }
    File chosen = chooser.getSelectedFile();
    chosen = new File(chosen.getParentFile(), withPdfExtension(chosen.getName()));
    if (chosen.exists() && JOptionPane.showConfirmDialog(this,
        chosen.getName() + " already exists. Replace it?", "Replace the file?",
        JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
      return null;
    }
    rememberFolder(chosen.getParentFile());
    return chosen.toPath().toAbsolutePath();
  }

  private static String withPdfExtension(String name) {
    return name.toLowerCase(Locale.ROOT).endsWith(".pdf") ? name : name + ".pdf";
  }

  private void combine() {
    stopEditing();
    List<Chapter> chapters = model.chapters();
    if (chapters.isEmpty()) {
      return;
    }
    Path output = chooseOutput();
    if (output == null) {
      return;
    }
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
    runCombine(chapters, output);
  }

  private void runCombine(List<Chapter> chapters, Path output) {
    setWorking(true);
    statusLabel.setText("Combining " + chapters.size() + " chapters…");
    TextRecognizer chosenRecognizer = searchableBox.isSelected() ? recognizer : null;
    new SwingWorker<Integer, String>() {
      @Override
      protected Integer doInBackground() throws Exception {
        return PdfChapterCombiner.combine(chapters, output, chosenRecognizer, this::publish);
      }

      @Override
      protected void process(List<String> messages) {
        statusLabel.setText(messages.get(messages.size() - 1));
      }

      @Override
      protected void done() {
        setWorking(false);
        try {
          int pagesGivenText = get();
          String searchable = chosenRecognizer == null ? ""
              : pagesGivenText == 0 ? " No scanned pages needed text."
              : " " + pagesGivenText + (pagesGivenText == 1 ? " scanned page was" : " scanned pages were")
                  + " made searchable.";
          statusLabel.setText("Saved " + output.getFileName() + " with " + chapters.size() + " chapters." + searchable);
          statusLabel.setForeground(new Color(0x059669));
        } catch (Exception problem) {
          Throwable cause = problem.getCause() != null ? problem.getCause() : problem;
          statusLabel.setText("Not saved.");
          statusLabel.setForeground(Theme.DANGER);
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
    searchableBox.setEnabled(!working && recognizer != null);
    statusLabel.setForeground(Theme.MUTED_TEXT);
    if (working) {
      removeButton.setEnabled(false);
      renameButton.setEnabled(false);
      upButton.setEnabled(false);
      downButton.setEnabled(false);
      combineButton.setEnabled(false);
      combineButton.setText("Combining…");
    } else {
      combineButton.setText("Combine and save…");
      String savedStatus = statusLabel.getText();
      updateButtons();
      statusLabel.setText(savedStatus);
    }
  }

  /** A small rounded pill with the number of chapters. */
  private static final class CountPill extends JLabel {
    CountPill() {
      setFont(Theme.font(12f, true));
      setForeground(Theme.ACCENT);
      setBorder(BorderFactory.createEmptyBorder(2, 9, 2, 9));
    }

    @Override
    protected void paintComponent(Graphics graphics) {
      Graphics2D painter = (Graphics2D) graphics.create();
      painter.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      painter.setColor(Theme.ACCENT_SOFT);
      painter.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
      painter.dispose();
      super.paintComponent(graphics);
    }
  }
}
