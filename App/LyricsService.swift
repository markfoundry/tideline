import Foundation
import os
import TidelineCore

/// The lyrics lookup (`LyricsLookup` in TidelineCore) with the real network and the app's cache folder.
struct LyricsService {
    private static let log = Logger(subsystem: "com.priyanshu.tideline", category: "lyrics")

    private let lookup = LyricsLookup(
        cacheDir: TidelinePaths.dataDir.appendingPathComponent("lyrics-cache", isDirectory: true),
        onError: { message in log.error("\(message, privacy: .public)") },
        fetch: { url in
            var request = URLRequest(url: url)
            request.timeoutInterval = 10
            request.setValue("Tideline/0.1", forHTTPHeaderField: "User-Agent")
            let (data, response) = try await URLSession.shared.data(for: request)
            return (data, (response as? HTTPURLResponse)?.statusCode ?? 0)
        })

    func lyrics(for track: NowPlaying) async -> LyricsResult {
        await lookup.lyrics(for: track)
    }
}
