package io.github.paulcarrick.pdfchaptercombiner;

import java.nio.file.Path;

/** One PDF file inside a chapter, and the title of its bookmark when the chapter has several. */
public record ChapterPart(Path file, String title) {
}
