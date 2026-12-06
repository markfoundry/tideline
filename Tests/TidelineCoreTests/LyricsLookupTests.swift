import XCTest
@testable import TidelineCore

final class LyricsLookupTests: XCTestCase {
    private struct Timeout: Error {}

    /// Answers each request with the next scripted step and records which API path was asked for.
    private final class FakeHTTP {
        var steps: [() throws -> (Data, Int)]
        var paths: [String] = []

        init(_ steps: [() throws -> (Data, Int)]) { self.steps = steps }

        func fetch(_ url: URL) async throws -> (data: Data, status: Int) {
            paths.append(url.lastPathComponent)
            guard !steps.isEmpty else { XCTFail("unexpected request \(url)"); throw Timeout() }
            let (data, status) = try steps.removeFirst()()
            return (data, status)
        }
    }

    private var dir: URL!
    private let track = NowPlaying(trackID: "spotify:track:1", title: "Slow Tide", artist: "The Band", album: "Album",
                                   durationMs: 200_000, positionMs: 0, positionAt: Date(), state: .playing)
    private let hit = Data(#"{"duration": 200, "syncedLyrics": "[00:01.00] one\n[00:05.00] two"}"#.utf8)

    override func setUp() {
        dir = FileManager.default.temporaryDirectory.appendingPathComponent("tideline-lyrics-\(UUID().uuidString)")
    }

    override func tearDown() {
        try? FileManager.default.removeItem(at: dir)
    }

    private func lookup(_ http: FakeHTTP, now: @escaping () -> Date = Date.init) -> LyricsLookup {
        LyricsLookup(cacheDir: dir, now: now, fetch: http.fetch)
    }

    private var cachedFiles: [String] { (try? FileManager.default.contentsOfDirectory(atPath: dir.path)) ?? [] }

    func testFoundLyricsAreReturnedAndCached() async {
        let http = FakeHTTP([{ (self.hit, 200) }])
        let first = await lookup(http).lyrics(for: track)
        guard case .found(let file) = first else { return XCTFail("expected lyrics") }
        XCTAssertTrue(file.synced)
        XCTAssertEqual(file.lines.map(\.text), ["one", "two"])
        let second = await lookup(http).lyrics(for: track)
        XCTAssertEqual(second, first)
        XCTAssertEqual(http.paths, ["get"])
    }

    func testATrackWithoutLyricsIsRememberedAsNone() async {
        let http = FakeHTTP([{ (Data(), 404) }, { (Data("[]".utf8), 200) }])
        let none = LyricsResult.found(.none(trackID: track.trackID))
        let first = await lookup(http).lyrics(for: track)
        let second = await lookup(http).lyrics(for: track)
        XCTAssertEqual(first, none)
        XCTAssertEqual(second, none)
        XCTAssertEqual(http.paths, ["get", "search"])
    }

    func testATimeoutIsAFailureAndIsAskedAgainNextTime() async {
        let http = FakeHTTP([{ throw Timeout() }, { (self.hit, 200) }])
        let first = await lookup(http).lyrics(for: track)
        XCTAssertEqual(first, .failed)
        XCTAssertEqual(cachedFiles, [], "a failure must not be cached")
        let second = await lookup(http).lyrics(for: track)
        guard case .found(let file) = second else { return XCTFail("expected lyrics on the second try") }
        XCTAssertTrue(file.synced)
    }

    func testAServerErrorIsAFailureAndSkipsTheSearch() async {
        let http = FakeHTTP([{ (Data(), 503) }])
        let result = await lookup(http).lyrics(for: track)
        XCTAssertEqual(result, .failed)
        XCTAssertEqual(http.paths, ["get"])
        XCTAssertEqual(cachedFiles, [])
    }

    func testAServerErrorOnTheSearchIsAFailure() async {
        let http = FakeHTTP([{ (Data(), 404) }, { (Data(), 500) }])
        let result = await lookup(http).lyrics(for: track)
        XCTAssertEqual(result, .failed)
        XCTAssertEqual(cachedFiles, [])
    }

    func testAnUnreadableBodyIsAFailure() async {
        let http = FakeHTTP([{ (Data("<html>gateway</html>".utf8), 200) }, { (Data(), 404) }, { (Data("nope".utf8), 200) }])
        let first = await lookup(http).lyrics(for: track)
        let second = await lookup(http).lyrics(for: track)
        XCTAssertEqual(first, .failed)
        XCTAssertEqual(second, .failed)
        XCTAssertEqual(cachedFiles, [])
    }

    func testAdsAreNeverLookedUp() async {
        var ad = track
        ad.trackID = "spotify:ad:9"
        let http = FakeHTTP([])
        let result = await lookup(http).lyrics(for: ad)
        XCTAssertEqual(result, .found(.none(trackID: "spotify:ad:9")))
        XCTAssertEqual(http.paths, [])
    }

    // MARK: retry schedule

    func testNothingIsDueUntilALookupFails() {
        XCTAssertFalse(LyricsRetrySchedule().isDue(at: .distantFuture))
    }

    func testTheWaitGrowsAndIsNeverShorterThanFiveSeconds() {
        let start = Date(timeIntervalSince1970: 1000)
        var schedule = LyricsRetrySchedule()
        var waits: [TimeInterval] = []
        for _ in 0..<8 {
            schedule.recordFailure(at: start)
            waits.append(schedule.nextAttempt!.timeIntervalSince(start))
        }
        XCTAssertEqual(waits, [5, 15, 30, 60, 120, 300, 300, 300])
        XCTAssertFalse(schedule.isDue(at: start.addingTimeInterval(299)))
        XCTAssertTrue(schedule.isDue(at: start.addingTimeInterval(300)))
        schedule.reset()
        XCTAssertEqual(schedule, LyricsRetrySchedule())
    }

    // MARK: what the panel shows

    func testAFailedLookupIsNotShownAsNoLyrics() {
        XCTAssertEqual(LyricsDisplay.resolve(enabled: true, lyrics: nil, failed: true), .failed)
        XCTAssertEqual(LyricsDisplay.failed.caption, "Couldn't load lyrics. Trying again.")
        XCTAssertEqual(LyricsDisplay.resolve(enabled: true, lyrics: nil, failed: false), .loading)
        XCTAssertEqual(LyricsDisplay.resolve(enabled: true, lyrics: .none(trackID: "t"), failed: false), .none)
        XCTAssertEqual(LyricsDisplay.none.caption, "No lyrics for this track")
        XCTAssertEqual(LyricsDisplay.resolve(enabled: false, lyrics: nil, failed: true), .off)
    }

    func testLyricsWinOverTheCaptions() {
        let line = [LyricLine(startMs: 0, text: "one")]
        XCTAssertEqual(LyricsDisplay.resolve(enabled: true, lyrics: LyricsFile(trackID: "t", synced: true, lines: line), failed: false), .synced)
        XCTAssertEqual(LyricsDisplay.resolve(enabled: true, lyrics: LyricsFile(trackID: "t", synced: false, lines: line), failed: false), .plain)
        XCTAssertEqual(LyricsDisplay.resolve(enabled: true, lyrics: LyricsFile(trackID: "t", synced: false, instrumental: true, lines: []),
                                             failed: false), .instrumental)
        XCTAssertNil(LyricsDisplay.synced.caption)
    }
}
