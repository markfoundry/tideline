import XCTest
@testable import TidelineCore

final class StoreTests: XCTestCase {
    func testNowPlayingRoundTrip() throws {
        let url = FileManager.default.temporaryDirectory.appendingPathComponent("tideline-test-\(UUID().uuidString)/now.json")
        defer { try? FileManager.default.removeItem(at: url.deletingLastPathComponent()) }
        let value = NowPlaying(trackID: "spotify:track:1", title: "T", artist: "A", album: "B", durationMs: 1000,
                               positionMs: 10, positionAt: Date(timeIntervalSince1970: 1234.567), state: .paused, artFile: "a.jpg")
        try Store.write(value, to: url)
        XCTAssertEqual(Store.readNowPlaying(from: url), value)
    }

    func testReadMissingOrCorruptReturnsNil() throws {
        XCTAssertNil(Store.readNowPlaying(from: URL(fileURLWithPath: "/nonexistent/now.json")))
        let url = FileManager.default.temporaryDirectory.appendingPathComponent("tideline-bad-\(UUID().uuidString).json")
        defer { try? FileManager.default.removeItem(at: url) }
        try "not json".write(to: url, atomically: true, encoding: .utf8)
        XCTAssertNil(Store.readNowPlaying(from: url))
    }

    func testSettingsDefaultToLyricsOnAndToggleSticks() throws {
        let dir = FileManager.default.temporaryDirectory.appendingPathComponent("tideline-settings-\(UUID().uuidString)")
        defer { try? FileManager.default.removeItem(at: dir) }
        let url = dir.appendingPathComponent("settings.json")
        XCTAssertTrue(Store.readSettings(from: url).lyricsEnabled)
        XCTAssertFalse(Store.toggleLyrics(url: url))
        XCTAssertFalse(Store.readSettings(from: url).lyricsEnabled)
        XCTAssertTrue(Store.toggleLyrics(url: url))
        XCTAssertTrue(Store.readSettings(from: url).lyricsEnabled)
    }

    func testCorruptSettingsFileFallsBackToLyricsOn() throws {
        let url = FileManager.default.temporaryDirectory.appendingPathComponent("tideline-bad-settings-\(UUID().uuidString).json")
        defer { try? FileManager.default.removeItem(at: url) }
        try "{ nope".write(to: url, atomically: true, encoding: .utf8)
        XCTAssertTrue(Store.readSettings(from: url).lyricsEnabled)
        XCTAssertFalse(Store.toggleLyrics(url: url))
    }

    func testTogglePlayPauseRewritesFile() throws {
        let url = FileManager.default.temporaryDirectory.appendingPathComponent("tideline-toggle-\(UUID().uuidString)/now.json")
        defer { try? FileManager.default.removeItem(at: url.deletingLastPathComponent()) }
        let now = Date(timeIntervalSince1970: 1_000_000)
        let playing = NowPlaying(trackID: "t", title: "T", artist: "A", album: "B", durationMs: 100_000,
                                 positionMs: 10_000, positionAt: now, state: .playing)
        try Store.write(playing, to: url)
        XCTAssertTrue(Store.togglePlayPause(at: now.addingTimeInterval(3), url: url))
        let after = Store.readNowPlaying(from: url)
        XCTAssertEqual(after?.state, .paused)
        XCTAssertEqual(after?.positionMs, 13_000)
        XCTAssertFalse(Store.togglePlayPause(url: URL(fileURLWithPath: "/nonexistent/now.json")))
    }
}
