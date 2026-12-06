import XCTest
@testable import TidelineCore

final class TimelineTests: XCTestCase {
    let lines = [
        LyricLine(startMs: 1000, text: "one"),
        LyricLine(startMs: 5000, text: "two"),
        LyricLine(startMs: 9000, text: ""),
        LyricLine(startMs: 12000, text: "four"),
    ]

    func testCurrentIndexBoundaries() {
        XCTAssertNil(LyricTimeline.currentIndex(in: lines, at: 0))
        XCTAssertEqual(LyricTimeline.currentIndex(in: lines, at: 1000), 0)
        XCTAssertEqual(LyricTimeline.currentIndex(in: lines, at: 4999), 0)
        XCTAssertEqual(LyricTimeline.currentIndex(in: lines, at: 5000), 1)
        XCTAssertEqual(LyricTimeline.currentIndex(in: lines, at: 99999), 3)
        XCTAssertNil(LyricTimeline.currentIndex(in: [], at: 500))
    }

    func testWindowShowsNoteForBlankAndClampsEnds() {
        let w = LyricTimeline.window(lines: lines, index: 1, next: 3)
        XCTAssertEqual(w, LyricWindow(previous: "one", current: "two", next: ["♪", "four"], currentIndex: 1))
        XCTAssertEqual(LyricTimeline.window(lines: lines, index: nil, next: 2).next, ["one", "two"])
        XCTAssertEqual(LyricTimeline.window(lines: [], index: nil, next: 2), .empty)
    }

    func testRowsKeepStableIdsAcrossEntries() {
        let before = LyricTimeline.window(lines: lines, index: 1, next: 2).rows
        let after = LyricTimeline.window(lines: lines, index: 2, next: 2).rows
        XCTAssertEqual(before.map(\.id), [0, 1, 2, 3])
        XCTAssertEqual(after.map(\.id), [1, 2, 3])
        XCTAssertEqual(before.filter(\.isCurrent).map(\.id), [1])
        XCTAssertEqual(after.filter(\.isCurrent).map(\.id), [2])
        // Before the first line, `next` starts at line 0 and nothing is current.
        XCTAssertEqual(LyricTimeline.window(lines: lines, index: nil, next: 2).rows.map(\.id), [0, 1])
    }

    func track(position: Int, state: PlaybackState = .playing, at now: Date) -> NowPlaying {
        NowPlaying(trackID: "t", title: "T", artist: "A", album: "B", durationMs: 20000,
                   positionMs: position, positionAt: now, state: state)
    }

    func testPositionAdvancesOnlyWhilePlayingAndClamps() {
        let now = Date(timeIntervalSince1970: 1_000_000)
        let playing = track(position: 4000, at: now)
        XCTAssertEqual(playing.positionMs(at: now.addingTimeInterval(2)), 6000)
        XCTAssertEqual(playing.positionMs(at: now.addingTimeInterval(500)), 20000)
        let paused = track(position: 4000, state: .paused, at: now)
        XCTAssertEqual(paused.positionMs(at: now.addingTimeInterval(30)), 4000)
    }

    func testPlannerShowsLineEarlyByLead() {
        let now = Date(timeIntervalSince1970: 1_000_000)
        // 4900 ms in; line two starts at 5000, inside the 250 ms lead, so it is already current.
        let plan = TimelinePlanner.plan(now: now, track: track(position: 4900, at: now),
                                        lyrics: LyricsFile(trackID: "t", synced: true, lines: lines))
        XCTAssertEqual(plan[0].lineIndex, 1)
    }

    func testTogglingPlaybackFreezesAndResumes() {
        let now = Date(timeIntervalSince1970: 1_000_000)
        let later = now.addingTimeInterval(2)
        let paused = track(position: 4000, at: now).togglingPlayback(at: later)
        XCTAssertEqual(paused.state, .paused)
        XCTAssertEqual(paused.positionMs, 6000)
        XCTAssertEqual(paused.positionAt, later)
        let resumed = paused.togglingPlayback(at: later.addingTimeInterval(10))
        XCTAssertEqual(resumed.state, .playing)
        XCTAssertEqual(resumed.positionMs, 6000)
        XCTAssertEqual(track(position: 1, state: .stopped, at: now).togglingPlayback(at: later).state, .stopped)
    }

    func testProgressWindowMatchesPosition() {
        let now = Date(timeIntervalSince1970: 1_000_000)
        let t = track(position: 4000, at: now)
        XCTAssertEqual(t.progressStart, now.addingTimeInterval(-4))
        XCTAssertEqual(t.progressEnd, now.addingTimeInterval(16))
        XCTAssertEqual(t.fraction(at: now), 0.2, accuracy: 0.0001)
    }

    func testPlannerSchedulesOneEntryPerFutureLine() {
        let now = Date(timeIntervalSince1970: 1_000_000)
        let t = track(position: 6000, at: now)
        let file = LyricsFile(trackID: "t", synced: true, lines: lines)
        let plan = TimelinePlanner.plan(now: now, track: t, lyrics: file)
        let lead = Double(LyricTimeline.displayLeadMs) / 1000
        XCTAssertEqual(plan.map(\.lineIndex), [1, 2, 3])
        XCTAssertEqual(plan[0].date, now)
        XCTAssertEqual(plan[1].date, now.addingTimeInterval(3 - lead))
        XCTAssertEqual(plan[2].date, now.addingTimeInterval(6 - lead))
    }

    func testPlannerSingleEntryWhenPausedOrUnsyncedOrWrongTrack() {
        let now = Date(timeIntervalSince1970: 1_000_000)
        func count(_ track: NowPlaying, _ file: LyricsFile?) -> Int {
            TimelinePlanner.plan(now: now, track: track, lyrics: file).count
        }
        let synced = LyricsFile(trackID: "t", synced: true, lines: lines)
        let unsynced = LyricsFile(trackID: "t", synced: false, lines: lines)
        let other = LyricsFile(trackID: "other", synced: true, lines: lines)
        XCTAssertEqual(count(track(position: 6000, state: .paused, at: now), synced), 1)
        XCTAssertEqual(count(track(position: 6000, at: now), unsynced), 1)
        XCTAssertEqual(count(track(position: 6000, at: now), other), 1)
        XCTAssertNil(TimelinePlanner.plan(now: now, track: track(position: 6000, at: now), lyrics: nil)[0].lineIndex)
    }

    func testPlannerRespectsMaxEntries() {
        let now = Date(timeIntervalSince1970: 1_000_000)
        let many = (0..<300).map { LyricLine(startMs: $0 * 1000, text: "l\($0)") }
        let file = LyricsFile(trackID: "t", synced: true, lines: many)
        let long = NowPlaying(trackID: "t", title: "", artist: "", album: "", durationMs: 400_000,
                              positionMs: 0, positionAt: now, state: .playing)
        XCTAssertLessThanOrEqual(TimelinePlanner.plan(now: now, track: long, lyrics: file, maxEntries: 10).count, 10)
    }

    // MARK: long songs (more lines than one widget timeline holds)

    private func longSong(lines count: Int, at now: Date) -> (NowPlaying, LyricsFile) {
        let many = (0..<count).map { LyricLine(startMs: 2000 + $0 * 1500, text: "l\($0)") }
        let track = NowPlaying(trackID: "t", title: "", artist: "", album: "", durationMs: 2000 + count * 1500 + 5000,
                               positionMs: 0, positionAt: now, state: .playing)
        return (track, LyricsFile(trackID: "t", synced: true, lines: many))
    }

    func testAShortSongNeedsNoReloadBeforeItEnds() {
        let now = Date(timeIntervalSince1970: 1_000_000)
        let (track, file) = longSong(lines: 40, at: now)
        let window = TimelinePlanner.window(now: now, track: track, lyrics: file)
        XCTAssertNil(window.reloadAt)
        XCTAssertEqual(window.entries.last?.lineIndex, 39)
    }

    func testAWindowThatLeavesLinesOutAsksForAReloadBeforeItRunsOut() {
        let now = Date(timeIntervalSince1970: 1_000_000)
        let (track, file) = longSong(lines: 300, at: now)
        let window = TimelinePlanner.window(now: now, track: track, lyrics: file)
        XCTAssertEqual(window.entries.count, 80)
        let reloadAt = try? XCTUnwrap(window.reloadAt)
        XCTAssertNotNil(reloadAt)
        XCTAssertEqual(reloadAt, window.entries[80 - 1 - TimelinePlanner.reloadMargin].date, "a few lines of slack for a late reload")
        XCTAssertGreaterThan(reloadAt!, now)
    }

    /// Plays a 300-line song through the widget: plan a window, show its entries until the reload, plan again.
    func testTheWidgetFollowsALongSongToItsLastLine() {
        let start = Date(timeIntervalSince1970: 1_000_000)
        let (track, file) = longSong(lines: 300, at: start)
        var now = start
        var shown: [Int] = []
        var reloads = 0
        while true {
            let window = TimelinePlanner.window(now: now, track: track, lyrics: file)
            XCTAssertLessThanOrEqual(window.entries.count, 80)
            let until = window.reloadAt ?? .distantFuture
            // WidgetKit shows each entry from its date until the next one, and stops at the reload.
            for entry in window.entries where entry.date <= until {
                if let index = entry.lineIndex, shown.last != index { shown.append(index) }
            }
            guard let reloadAt = window.reloadAt else { break }
            XCTAssertGreaterThan(reloadAt, now, "every reload must move forward")
            now = reloadAt
            reloads += 1
            if reloads > 50 { return XCTFail("the widget keeps reloading without reaching the end") }
        }
        XCTAssertEqual(shown, Array(0..<300), "every line is shown, in order, none skipped")
        XCTAssertLessThanOrEqual(reloads, 4, "a 300-line song costs a handful of reloads, well inside WidgetKit's budget")
    }

    func testALateReloadStillLandsOnTheRightLine() {
        let start = Date(timeIntervalSince1970: 1_000_000)
        let (track, file) = longSong(lines: 300, at: start)
        let first = TimelinePlanner.window(now: start, track: track, lyrics: file)
        // WidgetKit delivers the reload four lines late: still inside the planned entries, so nothing froze.
        let late = first.reloadAt!.addingTimeInterval(4 * 1.5)
        XCTAssertLessThanOrEqual(late, first.entries.last!.date)
        let second = TimelinePlanner.window(now: late, track: track, lyrics: file)
        let expected = LyricTimeline.currentIndex(in: file.lines, at: track.positionMs(at: late) + LyricTimeline.displayLeadMs)
        XCTAssertEqual(second.entries.first?.lineIndex, expected)
    }

    func testAPausedLongSongPlansOneEntryAndNoReload() {
        let now = Date(timeIntervalSince1970: 1_000_000)
        var (track, file) = longSong(lines: 300, at: now)
        track.state = .paused
        let window = TimelinePlanner.window(now: now, track: track, lyrics: file)
        XCTAssertEqual(window.entries.count, 1)
        XCTAssertNil(window.reloadAt)
    }

    // MARK: the AppleScript reply

    func testReplyParsesTheEightFields() {
        let text = ["playing", "spotify:track:1", "Slow Tide", "The Band", "Album", "200000", "1500", "https://i.scdn.co/image/abc"]
        let expected = SpotifyReply(state: "playing", trackID: "spotify:track:1", title: "Slow Tide", artist: "The Band", album: "Album",
                                    durationMs: 200_000, positionMs: 1500, artworkURL: "https://i.scdn.co/image/abc")
        XCTAssertEqual(SpotifyReply.parse(text.joined(separator: "\t")), expected)
    }

    func testATabInTheTitleDoesNotBreakTheReply() {
        let reply = SpotifyReply.parse("paused\tspotify:track:1\tSlow\tTide\tThe Band\tAlbum\t200000\t1500\t")
        XCTAssertEqual(reply?.title, "Slow Tide")
        XCTAssertEqual(reply?.artist, "The Band")
        XCTAssertEqual(reply?.album, "Album")
        XCTAssertEqual(reply?.durationMs, 200_000)
        XCTAssertEqual(reply?.positionMs, 1500)
        XCTAssertEqual(reply?.artworkURL, "")
    }

    func testAReplyThatIsNotATrackIsRejected() {
        XCTAssertNil(SpotifyReply.parse("stopped"))
        XCTAssertNil(SpotifyReply.parse("playing\tid\ttitle\tartist\talbum\tnot a number\t5\turl"))
        XCTAssertNil(SpotifyReply.parse("playing\tid\ttitle\tartist\t200000\t5\turl"))
    }
}
