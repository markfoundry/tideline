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
}
