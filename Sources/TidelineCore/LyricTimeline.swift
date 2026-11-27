import Foundation

/// One visible lyric line. `id` is the line's index in the song, so the same line keeps the same
/// identity from one widget entry to the next and can slide instead of being redrawn.
public struct LyricRow: Equatable, Identifiable {
    public let id: Int
    public let text: String
    public let isCurrent: Bool
}

public struct LyricWindow: Equatable {
    public var previous: String?
    public var current: String?
    public var next: [String]
    /// Index of `current` in the song. Nil before the first line, when `next` starts at line 0.
    public var currentIndex: Int?

    public init(previous: String? = nil, current: String? = nil, next: [String] = [], currentIndex: Int? = nil) {
        self.previous = previous
        self.current = current
        self.next = next
        self.currentIndex = currentIndex
    }

    public static let empty = LyricWindow(previous: nil, current: nil, next: [])

    public var rows: [LyricRow] {
        var rows: [LyricRow] = []
        let base = currentIndex ?? 0
        if let previous { rows.append(LyricRow(id: base - 1, text: previous, isCurrent: false)) }
        if let current { rows.append(LyricRow(id: base, text: current, isCurrent: true)) }
        let firstNext = current == nil ? base : base + 1
        for (offset, text) in next.enumerated() { rows.append(LyricRow(id: firstNext + offset, text: text, isCurrent: false)) }
        return rows
    }
}

public enum LyricTimeline {
    /// Lines are shown this much early. A line that arrives late reads as lag, an early one does not.
    public static let displayLeadMs = 250

    /// Index of the line being sung at `positionMs`: the last line that has started. Nil before the first line.
    public static func currentIndex(in lines: [LyricLine], at positionMs: Int) -> Int? {
        var low = 0, high = lines.count - 1, found: Int?
        while low <= high {
            let mid = (low + high) / 2
            if lines[mid].startMs <= positionMs { found = mid; low = mid + 1 } else { high = mid - 1 }
        }
        return found
    }

    /// Current line plus neighbours. Blank lines (instrumental gaps) show as a note.
    public static func window(lines: [LyricLine], index: Int?, next count: Int) -> LyricWindow {
        func text(_ i: Int) -> String { lines[i].text.isEmpty ? "♪" : lines[i].text }
        guard !lines.isEmpty else { return .empty }
        guard let index else {
            return LyricWindow(previous: nil, current: nil, next: (0..<min(count, lines.count)).map(text), currentIndex: nil)
        }
        let nextRange = (index + 1)..<min(index + 1 + count, lines.count)
        return LyricWindow(previous: index > 0 ? text(index - 1) : nil, current: text(index),
                           next: nextRange.map(text), currentIndex: index)
    }
}

public struct PlannedEntry: Equatable {
    public var date: Date
    public var lineIndex: Int?

    public init(date: Date, lineIndex: Int?) {
        self.date = date
        self.lineIndex = lineIndex
    }
}

/// Decides which widget timeline entries to schedule. One entry now, then one per lyric line
/// that starts within the horizon, so the widget advances without the host waking it.
public enum TimelinePlanner {
    public static func plan(now: Date, track: NowPlaying, lyrics: LyricsFile?,
                            maxEntries: Int = 80, horizon: TimeInterval = 20 * 60) -> [PlannedEntry] {
        let lines = (lyrics?.synced == true && lyrics?.trackID == track.trackID) ? lyrics?.lines ?? [] : []
        let position = track.positionMs(at: now) + LyricTimeline.displayLeadMs
        let first = PlannedEntry(date: now, lineIndex: lines.isEmpty ? nil : LyricTimeline.currentIndex(in: lines, at: position))
        guard track.state == .playing, !lines.isEmpty else { return [first] }

        var entries = [first]
        let startAfter = (first.lineIndex ?? -1) + 1
        for index in startAfter..<lines.count {
            let startMs = lines[index].startMs - LyricTimeline.displayLeadMs
            let date = track.positionAt.addingTimeInterval(Double(startMs - track.positionMs) / 1000)
            if date <= now { continue }
            if date > now.addingTimeInterval(horizon) || lines[index].startMs > track.durationMs || entries.count >= maxEntries { break }
            entries.append(PlannedEntry(date: date, lineIndex: index))
        }
        return entries
    }
}
