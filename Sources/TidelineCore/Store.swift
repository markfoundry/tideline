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

    /// A missing or unreadable file means the defaults (lyrics on).
    public static func readSettings(from url: URL = TidelinePaths.settingsFile) -> TidelineSettings {
        read(TidelineSettings.self, from: url) ?? TidelineSettings()
    }

    public static func writeSettings(_ settings: TidelineSettings, to url: URL = TidelinePaths.settingsFile) {
        try? write(settings, to: url)
    }

    /// Flips the lyrics switch and returns the new value. The widget calls this from its button, so the very next
    /// timeline reload already shows the change; the host learns of it from the Darwin command.
    @discardableResult
    public static func toggleLyrics(url: URL = TidelinePaths.settingsFile) -> Bool {
        var settings = readSettings(from: url)
        settings.lyricsEnabled.toggle()
        writeSettings(settings, to: url)
        return settings.lyricsEnabled
    }

    /// Flips play/pause in `now.json` right away. The widget calls this from its button so the very next
    /// timeline reload already shows the new state, before the host has talked to Spotify.
    @discardableResult
    public static func togglePlayPause(at now: Date = Date(), url: URL = TidelinePaths.nowFile) -> Bool {
        guard let current = readNowPlaying(from: url), current.state != .stopped else { return false }
        return (try? write(current.togglingPlayback(at: now), to: url)) != nil
    }
}
