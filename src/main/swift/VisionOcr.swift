// Reads the text in images with Apple's Vision framework (built into macOS, free to use).
// Usage: vision-ocr image1.png image2.png ...
// Prints one line of JSON per image:
//   {"image": "path", "words": [{"text": "...", "x": 0.1, "y": 0.8, "width": 0.2, "height": 0.02}]}
// Places are fractions of the image, measured from its lower-left corner (as in a PDF).
import Foundation
import Vision
import AppKit

func wordsOf(_ observation: VNRecognizedTextObservation) -> [[String: Any]] {
  guard let candidate = observation.topCandidates(1).first else { return [] }
  let text = candidate.string
  var words: [[String: Any]] = []
  var start = text.startIndex
  while start < text.endIndex {
    // Skip spaces, then take everything up to the next space as one word.
    while start < text.endIndex && text[start].isWhitespace { start = text.index(after: start) }
    if start >= text.endIndex { break }
    var end = start
    while end < text.endIndex && !text[end].isWhitespace { end = text.index(after: end) }
    let range = start..<end
    let box = (try? candidate.boundingBox(for: range))?.boundingBox ?? observation.boundingBox
    words.append([
      "text": String(text[range]),
      "x": Double(box.minX), "y": Double(box.minY),
      "width": Double(box.width), "height": Double(box.height),
    ])
    start = end
  }
  return words
}

func recognize(_ path: String) -> [String: Any] {
  guard let image = NSImage(contentsOfFile: path),
        let cgImage = image.cgImage(forProposedRect: nil, context: nil, hints: nil) else {
    return ["image": path, "error": "could not read the image"]
  }
  let request = VNRecognizeTextRequest()
  request.recognitionLevel = .accurate
  request.usesLanguageCorrection = true
  if #available(macOS 13.0, *) {
    request.automaticallyDetectsLanguage = true
  }
  do {
    try VNImageRequestHandler(cgImage: cgImage, options: [:]).perform([request])
  } catch {
    return ["image": path, "error": error.localizedDescription]
  }
  let observations = request.results ?? []
  return ["image": path, "words": observations.flatMap(wordsOf)]
}

for path in CommandLine.arguments.dropFirst() {
  autoreleasepool {
    let result = recognize(path)
    if let data = try? JSONSerialization.data(withJSONObject: result),
       let line = String(data: data, encoding: .utf8) {
      print(line)
      fflush(stdout)
    }
  }
}
