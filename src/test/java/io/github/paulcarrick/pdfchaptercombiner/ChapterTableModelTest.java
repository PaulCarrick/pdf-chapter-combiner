package io.github.paulcarrick.pdfchaptercombiner;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class ChapterTableModelTest {
  private ChapterTableModel modelWith(String... names) {
    ChapterTableModel model = new ChapterTableModel();
    model.addFiles(0, java.util.Arrays.stream(names).map(Path::of).toList());
    return model;
  }

  private List<String> titles(ChapterTableModel model) {
    return model.chapters().stream().map(Chapter::title).toList();
  }

  @Test
  void movesRowsUpDownAndByDragging() {
    ChapterTableModel model = modelWith("A.pdf", "B.pdf", "C.pdf", "D.pdf");
    assertEquals(1, model.move(new int[] {2}, 1));
    assertEquals(List.of("A", "C", "B", "D"), titles(model));
    assertEquals(2, model.move(new int[] {0, 1}, 4));
    assertEquals(List.of("B", "D", "A", "C"), titles(model));
    assertEquals(0, model.move(new int[] {3}, 0));
    assertEquals(List.of("C", "B", "D", "A"), titles(model));
  }

  @Test
  void editsTitlesAndKeepsTheOldOneWhenBlank() {
    ChapterTableModel model = modelWith("01_intro.pdf");
    model.setValueAt("  Welcome  ", 0, ChapterTableModel.TITLE_COLUMN);
    assertEquals(List.of("Welcome"), titles(model));
    model.setValueAt("   ", 0, ChapterTableModel.TITLE_COLUMN);
    assertEquals(List.of("Welcome"), titles(model));
  }

  @Test
  void removesRows() {
    ChapterTableModel model = modelWith("A.pdf", "B.pdf", "C.pdf");
    model.remove(new int[] {0, 2});
    assertEquals(List.of("B"), titles(model));
  }
}
