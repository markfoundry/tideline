import Foundation

/// JSON files shared between the host app (writer) and the widget (reader).
public enum Store {
    static let encoder: JSONEncoder = {
        let e = JSONEncoder()
        e.dateEncodingStrategy = .millisecondsSince1970
        return e
    }()
    static let decoder: JSONDecoder = {
        let d = JSONDecoder()
        d.dateDecodingStrategy = .millisecondsSince1970
        return d
    }()

    public static func write<T: Encodable>(_ value: T, to url: URL) throws {
        try FileManager.default.createDirectory(at: url.deletingLastPathComponent(), withIntermediateDirectories: true)
        try encoder.encode(value).write(to: url, options: .atomic)
    }

    public static func read<T: Decodable>(_ type: T.Type, from url: URL) -> T? {
        guard let data = try? Data(contentsOf: url) else { return nil }
        return try? decoder.decode(type, from: data)
    }

    public static func readNowPlaying(from url: URL = TidelinePaths.nowFile) -> NowPlaying? {
        read(NowPlaying.self, from: url)
    }

    public static func readLyrics(from url: URL = TidelinePaths.lyricsFile) -> LyricsFile? {
        read(LyricsFile.self, from: url)
    }

    /// Flips play/pause in `now.json` right away. The widget calls this from its button so the very next
    /// timeline reload already shows the new state, before the host has talked to Spotify.
    @discardableResult
    public static func togglePlayPause(at now: Date = Date(), url: URL = TidelinePaths.nowFile) -> Bool {
        guard let current = readNowPlaying(from: url), current.state != .stopped else { return false }
        return (try? write(current.togglingPlayback(at: now), to: url)) != nil
    }
}
