import Foundation
import os
import TidelineCore

private struct LRCLibTrack: Decodable {
    var duration: Double?
    var instrumental: Bool?
    var plainLyrics: String?
    var syncedLyrics: String?
}

/// Looks lyrics up on LRCLIB (free, no key). Exact match first, then a search filtered by duration,
/// because a plain search can return the wrong album. Results are cached on disk.
struct LyricsService {
    private let log = Logger(subsystem: "com.priyanshu.tideline", category: "lyrics")
    private let base = URL(string: "https://lrclib.net/api")!
    private let missTTL: TimeInterval = 6 * 3600

    private var cacheDir: URL { TidelinePaths.dataDir.appendingPathComponent("lyrics-cache", isDirectory: true) }

    func lyrics(for track: NowPlaying) async -> LyricsFile {
        if track.trackID.hasPrefix("spotify:ad") { return .none(trackID: track.trackID) }
        if let cached = readCache(track.trackID) { return cached }
        let seconds = Int((Double(track.durationMs) / 1000).rounded())

        var found = await get(path: "get", query: [
            "track_name": track.title, "artist_name": track.artist,
            "album_name": track.album, "duration": String(seconds),
        ])
        if case .miss = found {
            found = await search(track: track, seconds: seconds)
        }
        switch found {
        case .failed:
            return .none(trackID: track.trackID)
        case .miss:
            let empty = LyricsFile.none(trackID: track.trackID)
            writeCache(empty)
            return empty
        case .hit(let item):
            let file = convert(item, trackID: track.trackID)
            writeCache(file)
            return file
        }
    }

    private enum Lookup {
        case hit(LRCLibTrack), miss, failed
    }

    private func get(path: String, query: [String: String]) async -> Lookup {
        var parts = URLComponents(url: base.appendingPathComponent(path), resolvingAgainstBaseURL: false)!
        parts.queryItems = query.map { URLQueryItem(name: $0.key, value: $0.value) }
        guard let url = parts.url else { return .failed }
        var request = URLRequest(url: url)
        request.timeoutInterval = 10
        request.setValue("Tideline/0.1", forHTTPHeaderField: "User-Agent")
        do {
            let (data, response) = try await URLSession.shared.data(for: request)
            let status = (response as? HTTPURLResponse)?.statusCode ?? 0
            if status == 404 { return .miss }
            guard status == 200, let item = try? JSONDecoder().decode(LRCLibTrack.self, from: data) else { return .failed }
            return .hit(item)
        } catch {
            log.error("LyricsService.get: \(error.localizedDescription, privacy: .public)")
            return .failed
        }
    }

    private func search(track: NowPlaying, seconds: Int) async -> Lookup {
        var parts = URLComponents(url: base.appendingPathComponent("search"), resolvingAgainstBaseURL: false)!
        parts.queryItems = [URLQueryItem(name: "track_name", value: track.title),
                            URLQueryItem(name: "artist_name", value: track.artist)]
        guard let url = parts.url else { return .failed }
        var request = URLRequest(url: url)
        request.timeoutInterval = 10
        request.setValue("Tideline/0.1", forHTTPHeaderField: "User-Agent")
        do {
            let (data, response) = try await URLSession.shared.data(for: request)
            guard (response as? HTTPURLResponse)?.statusCode == 200,
                  let items = try? JSONDecoder().decode([LRCLibTrack].self, from: data) else { return .failed }
            let close = items.filter { abs(Int(($0.duration ?? 0).rounded()) - seconds) <= 2 }
            let pick = close.first { !($0.syncedLyrics ?? "").isEmpty }
                ?? close.first { !($0.plainLyrics ?? "").isEmpty }
            return pick.map(Lookup.hit) ?? .miss
        } catch {
            log.error("LyricsService.search: \(error.localizedDescription, privacy: .public)")
            return .failed
        }
    }

    private func convert(_ item: LRCLibTrack, trackID: String) -> LyricsFile {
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
            if Date().timeIntervalSince(modified ?? .distantPast) > missTTL { return nil }
        }
        return file
    }

    private func writeCache(_ file: LyricsFile) {
        try? Store.write(file, to: cacheURL(file.trackID))
    }
}
