package io.github.paulcarrick.pdfchaptercombiner;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ChapterTitlesTest {
  @ParameterizedTest
  @CsvSource(delimiter = '|', value = {
      "Introduction.pdf | Introduction",
      "the_book_of_ruth.pdf | the book of ruth",
      "Part-One--Beginnings.PDF | Part One Beginnings",
      "01 Introduction.pdf | Introduction",
      "01_Introduction.pdf | Introduction",
      "01-Introduction.pdf | Introduction",
      "1. Getting started.pdf | Getting started",
      "2) Second steps.pdf | Second steps",
      "3 - Third.pdf | Third",
      "10_Ten.pdf | Ten",
      "2 Corinthians.pdf | 2 Corinthians",
      "1984.pdf | 1984",
      "01.pdf | 01",
      "Report v1.2.pdf | Report v1.2",
      "no extension | no extension",
      "/some/folder/03 Notes.pdf | Notes",
      ".pdf | .pdf",
      "'   ' | Untitled",
  })
  void makesATitleFromTheFileName(String fileName, String title) {
    assertEquals(title, ChapterTitles.fromFileName(fileName));
  }

  @ParameterizedTest
  @CsvSource(delimiter = '|', value = {
      "02_The-Letters | The Letters",
      "Vol.2 | Vol.2",
      "Book/Part One/ | Part One",
  })
  void makesATitleFromTheFolderName(String folderName, String title) {
    assertEquals(title, ChapterTitles.fromFolderName(folderName));
  }
}
