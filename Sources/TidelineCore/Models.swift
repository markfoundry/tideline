import Foundation

public enum PlaybackState: String, Codable, Equatable {
    case playing, paused, stopped
}

/// What the host knows about the current track. Written to `now.json` for the widget.
public struct NowPlaying: Codable, Equatable {
    public var trackID: String
    public var title: String
    public var artist: String
    public var album: String
    public var durationMs: Int
    /// Playback position at `positionAt`.
    public var positionMs: Int
    public var positionAt: Date
    public var state: PlaybackState
    /// File name inside `TidelinePaths.dataDir`.
    public var artFile: String?

    public init(trackID: String, title: String, artist: String, album: String, durationMs: Int,
                positionMs: Int, positionAt: Date, state: PlaybackState, artFile: String? = nil) {
        self.trackID = trackID
        self.title = title
        self.artist = artist
        self.album = album
        self.durationMs = durationMs
        self.positionMs = positionMs
        self.positionAt = positionAt
        self.state = state
        self.artFile = artFile
    }

    /// Position at `date`. Only advances while playing, clamped to the track.
    public func positionMs(at date: Date) -> Int {
        guard state == .playing else { return min(max(positionMs, 0), max(durationMs, 0)) }
        let elapsed = Int((date.timeIntervalSince(positionAt) * 1000).rounded())
        return min(max(positionMs + elapsed, 0), max(durationMs, 0))
    }

    /// The state straight after a play/pause tap: flipped, with the position frozen or resumed from `now`.
    /// Used to update the UI before Spotify confirms. Stopped stays stopped.
    public func togglingPlayback(at now: Date) -> NowPlaying {
        guard state != .stopped else { return self }
        var copy = self
        copy.positionMs = positionMs(at: now)
        copy.positionAt = now
        copy.state = state == .playing ? .paused : .playing
        return copy
    }

    /// Wall-clock time at which position 0 would have been, for timer-based progress views.
    public var progressStart: Date { positionAt.addingTimeInterval(-Double(positionMs) / 1000) }
    public var progressEnd: Date { progressStart.addingTimeInterval(Double(durationMs) / 1000) }

    public func fraction(at date: Date) -> Double {
        guard durationMs > 0 else { return 0 }
        return Double(positionMs(at: date)) / Double(durationMs)
    }
}

public struct LyricLine: Codable, Equatable {
    public var startMs: Int
    public var text: String

    public init(startMs: Int, text: String) {
        self.startMs = startMs
        self.text = text
    }
}

/// Lyrics for one track. `synced == false` means plain text, so `startMs` is meaningless.
public struct LyricsFile: Codable, Equatable {
    public var trackID: String
    public var synced: Bool
    public var instrumental: Bool
    public var lines: [LyricLine]

    public init(trackID: String, synced: Bool, instrumental: Bool = false, lines: [LyricLine]) {
        self.trackID = trackID
        self.synced = synced
        self.instrumental = instrumental
        self.lines = lines
    }

    public static func none(trackID: String) -> LyricsFile {
        LyricsFile(trackID: trackID, synced: false, lines: [])
    }
}

/// The text reply of the AppleScript that reads Spotify: eight fields joined by tabs
/// (state, id, title, artist, album, duration, position, artwork URL).
public struct SpotifyReply: Equatable {
    public var state: String
    public var trackID: String
    public var title: String
    public var artist: String
    public var album: String
    public var durationMs: Int
    public var positionMs: Int
    public var artworkURL: String

    /// Nil when the reply is not a track. A tab inside a title, artist or album adds fields in the middle; the
    /// first two and the last three never contain one, so they are read from the ends and the extra pieces are
    /// put back into the title (the usual place for one), joined by a space.
    public static func parse(_ text: String) -> SpotifyReply? {
        let parts = text.components(separatedBy: "\t")
        guard parts.count >= 8, let duration = Int(parts[parts.count - 3]), let position = Int(parts[parts.count - 2]) else { return nil }
        let middle = Array(parts[2..<(parts.count - 3)])
        let extra = middle.count - 3
        return SpotifyReply(state: parts[0], trackID: parts[1], title: middle[0...extra].joined(separator: " "),
                            artist: middle[extra + 1], album: middle[extra + 2], durationMs: duration, positionMs: position,
                            artworkURL: parts[parts.count - 1])
    }
}
