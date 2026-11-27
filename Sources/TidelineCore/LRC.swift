import Foundation

/// Parses LRC text (`[mm:ss.xx] line`). Handles several timestamps on one line, `[mm:ss]` and
/// three-digit fractions, and skips metadata tags such as `[ar:Artist]`.
public enum LRCParser {
    public static func parse(_ text: String) -> [LyricLine] {
        var lines: [LyricLine] = []
        for raw in text.split(whereSeparator: \.isNewline) {
            var rest = Substring(raw)
            var stamps: [Int] = []
            while rest.hasPrefix("["), let close = rest.firstIndex(of: "]") {
                let tag = rest[rest.index(after: rest.startIndex)..<close]
                rest = rest[rest.index(after: close)...]
                if let ms = timestampMs(tag) { stamps.append(ms) } else if stamps.isEmpty { break }
            }
            guard !stamps.isEmpty else { continue }
            let content = rest.trimmingCharacters(in: .whitespaces)
            for ms in stamps { lines.append(LyricLine(startMs: ms, text: content)) }
        }
        return lines.sorted { $0.startMs < $1.startMs }
    }

    /// `mm:ss`, `mm:ss.x`, `mm:ss.xx` or `mm:ss.xxx`. Returns nil for metadata tags.
    static func timestampMs(_ tag: Substring) -> Int? {
        let parts = tag.split(separator: ":", omittingEmptySubsequences: false)
        guard parts.count == 2, let minutes = Int(parts[0]) else { return nil }
        let secParts = parts[1].split(separator: ".", omittingEmptySubsequences: false)
        guard (1...2).contains(secParts.count), let seconds = Int(secParts[0]), seconds < 100 else { return nil }
        var fraction = 0
        if secParts.count == 2 {
            let digits = String(secParts[1].prefix(3))
            guard let value = Int(digits) else { return nil }
            fraction = value * Int(pow(10, Double(3 - digits.count)))
        }
        return (minutes * 60 + seconds) * 1000 + fraction
    }
}
