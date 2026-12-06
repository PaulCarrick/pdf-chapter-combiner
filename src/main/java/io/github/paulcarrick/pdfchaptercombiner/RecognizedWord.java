package io.github.paulcarrick.pdfchaptercombiner;

/**
 * A word read from a page image, with its box as fractions of the image (0 to 1), measured from
 * the lower-left corner, as in a PDF.
 */
public record RecognizedWord(String text, double x, double y, double width, double height) {
}
