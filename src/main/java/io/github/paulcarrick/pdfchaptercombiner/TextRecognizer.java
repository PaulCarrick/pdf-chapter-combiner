package io.github.paulcarrick.pdfchaptercombiner;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/** Reads the words in page images (optical character recognition). */
public interface TextRecognizer {
  /** A short name to show, such as "Apple Vision". */
  String name();

  /** The words of each image, by image. */
  Map<Path, List<RecognizedWord>> recognize(List<Path> images) throws IOException;
}
