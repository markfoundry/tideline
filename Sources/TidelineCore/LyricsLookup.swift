import Foundation

/// The outcome of one lyrics lookup. "This track has no lyrics" is an answer (`.found` with no lines) and is cached.
/// `.failed` means no answer came back (offline, timeout, server error, unreadable body): never cached, tried again.
public enum LyricsResult: Equatable {
    case found(LyricsFile)
    case failed
}

/// Looks lyrics up on LRCLIB (free, no key). Exact match first, then a search filtered by duration, because a
/// plain search can return the wrong album. Answers are cached on disk. The network is passed in, so tests can
/// stand in for it.
public struct LyricsLookup {
    /// One GET. Returns the body and the HTTP status, or throws on a network error.
    public typealias Fetch = (URL) async throws -> (data: Data, status: Int)

    private struct Item: Decodable {
        var duration: Double?
        var instrumental: Bool?
        var plainLyrics: String?
        var syncedLyrics: String?
    }

    private enum Lookup {
        case hit(Item), miss, failed
    }

    private let cacheDir: URL
    private let fetch: Fetch
    private let now: () -> Date
    private let onError: (String) -> Void
    private let base = URL(string: "https://lrclib.net/api")!
    private let missTTL: TimeInterval = 6 * 3600

    public init(cacheDir: URL, now: @escaping () -> Date = Date.init, onError: @escaping (String) -> Void = { _ in },
                fetch: @escaping Fetch) {
        self.cacheDir = cacheDir
        self.fetch = fetch
        self.now = now
        self.onError = onError
    }

    public func lyrics(for track: NowPlaying) async -> LyricsResult {
        if track.trackID.hasPrefix("spotify:ad") { return .found(.none(trackID: track.trackID)) }
        if let cached = readCache(track.trackID) { return .found(cached) }
        let seconds = Int((Double(track.durationMs) / 1000).rounded())

        var found = await get(query: [
            "track_name": track.title, "artist_name": track.artist,
            "album_name": track.album, "duration": String(seconds),
        ])
        if case .miss = found {
            found = await search(track: track, seconds: seconds)
        }
        switch found {
        case .failed:
            return .failed
        case .miss:
            let empty = LyricsFile.none(trackID: track.trackID)
            writeCache(empty)
            return .found(empty)
        case .hit(let item):
            let file = convert(item, trackID: track.trackID)
            writeCache(file)
            return .found(file)
        }
    }

    private func url(path: String, query: [String: String]) -> URL? {
        var parts = URLComponents(url: base.appendingPathComponent(path), resolvingAgainstBaseURL: false)
        parts?.queryItems = query.sorted { $0.key < $1.key }.map { URLQueryItem(name: $0.key, value: $0.value) }
        return parts?.url
    }

    private func get(query: [String: String]) async -> Lookup {
        guard let url = url(path: "get", query: query) else { return .failed }
        do {
            let (data, status) = try await fetch(url)
            if status == 404 { return .miss }
            guard status == 200 else {
                onError("LyricsLookup.get: status_code=\(status)")
                return .failed
            }
            guard let item = try? JSONDecoder().decode(Item.self, from: data) else {
                onError("LyricsLookup.get: unreadable body")
                return .failed
            }
            return .hit(item)
        } catch {
            onError("LyricsLookup.get: \(error.localizedDescription)")
            return .failed
        }
    }

    private func search(track: NowPlaying, seconds: Int) async -> Lookup {
        guard let url = url(path: "search", query: ["track_name": track.title, "artist_name": track.artist]) else { return .failed }
        do {
            let (data, status) = try await fetch(url)
            guard status == 200, let items = try? JSONDecoder().decode([Item].self, from: data) else {
                onError("LyricsLookup.search: status_code=\(status) or unreadable body")
                return .failed
            }
            let close = items.filter { abs(Int(($0.duration ?? 0).rounded()) - seconds) <= 2 }
            let pick = close.first { !($0.syncedLyrics ?? "").isEmpty }
                ?? close.first { !($0.plainLyrics ?? "").isEmpty }
            return pick.map(Lookup.hit) ?? .miss
        } catch {
            onError("LyricsLookup.search: \(error.localizedDescription)")
            return .failed
        }
    }

    private func convert(_ item: Item, trackID: String) -> LyricsFile {
        if item.instrumental == true { return LyricsFile(trackID: trackID, synced: false, instrumental: true, lines: []) }
        if let synced = item.syncedLyrics, case let lines = LRCParser.parse(synced), !lines.isEmpty {
            return LyricsFile(trackID: trackID, synced: true, lines: lines)
        }
        let plain = (item.plainLyrics ?? "").split(whereSeparator: \.isNewline).map { LyricLine(startMs: 0, text: String($0)) }
        return LyricsFile(trackID: trackID, synced: false, lines: plain)
    }

    private func cacheURL(_ trackID: String) -> URL {
        let safe = trackID.map { $0.isLetter || $0.isNumber ? String($0) : "_" }.joined()
        return cacheDir.appendingPathComponent("\(safe).json")
    }

    private func readCache(_ trackID: String) -> LyricsFile? {
        let url = cacheURL(trackID)
        guard let file = Store.read(LyricsFile.self, from: url) else { return nil }
        if file.lines.isEmpty && !file.instrumental {
            let modified = (try? url.resourceValues(forKeys: [.contentModificationDateKey]))?.contentModificationDate
            if now().timeIntervalSince(modified ?? .distantPast) > missTTL { return nil }
        }
        return file
    }

    private func writeCache(_ file: LyricsFile) {
        try? Store.write(file, to: cacheURL(file.trackID))
    }
}

/// When to ask for lyrics again after a failed lookup: a little later each time, so a dead connection is not hammered.
public struct LyricsRetrySchedule: Equatable {
    static let delays: [TimeInterval] = [5, 15, 30, 60, 120, 300]

    public private(set) var failures = 0
    public private(set) var nextAttempt: Date?

    public init() {}

    public mutating func recordFailure(at date: Date) {
        let delay = Self.delays[min(failures, Self.delays.count - 1)]
        failures += 1
        nextAttempt = date.addingTimeInterval(delay)
    }

    /// True once the wait after the last failure is over. False when nothing has failed.
    public func isDue(at date: Date) -> Bool {
        guard let nextAttempt else { return false }
        return date >= nextAttempt
    }

    public mutating func reset() {
        self = LyricsRetrySchedule()
    }
}

/// What the lyrics area shows for the current track.
public enum LyricsDisplay: Equatable {
    case off, loading, failed, instrumental, none, plain, synced

    public static func resolve(enabled: Bool, lyrics: LyricsFile?, failed: Bool) -> LyricsDisplay {
        if !enabled { return .off }
        guard let lyrics else { return failed ? .failed : .loading }
        if lyrics.instrumental { return .instrumental }
        if lyrics.lines.isEmpty { return .none }
        return lyrics.synced ? .synced : .plain
    }

    /// The caption over the cover art. Nil when lyrics are shown instead.
    public var caption: String? {
        switch self {
        case .off: return "Lyrics are off"
        case .loading: return "Looking for lyrics…"
        case .failed: return "Couldn't load lyrics. Trying again."
        case .instrumental: return "Instrumental"
        case .none: return "No lyrics for this track"
        case .plain, .synced: return nil
        }
    }
}
