import AppKit
import TidelineCore
import WidgetKit

struct TrackEntry: TimelineEntry {
    let date: Date
    let track: NowPlaying?
    let art: NSImage?
    let lyrics: LyricWindow
    let hasSyncedLyrics: Bool
    /// The user's lyrics switch. Off shows the cover layout, with the switch to turn lyrics back on.
    var lyricsEnabled: Bool = true

    static func nothing(at date: Date) -> TrackEntry {
        TrackEntry(date: date, track: nil, art: nil, lyrics: .empty, hasSyncedLyrics: false)
    }

    static var sample: TrackEntry {
        let now = Date()
        let track = NowPlaying(trackID: "sample", title: "Slow Tide Signal", artist: "Halcyon Static",
                               album: "Low Orbit Summer", durationMs: 228_000, positionMs: 102_000,
                               positionAt: now, state: .paused)
        let window = LyricWindow(previous: "I keep the radio turned down low", current: "So only the two of us know",
                                 next: ["Every wave that left the shore", "Comes back softer than before",
                                        "We count the boats along the bay"])
        return TrackEntry(date: now, track: track, art: nil, lyrics: window, hasSyncedLyrics: true)
    }
}

extension TrackEntry {
    /// The cover art fills the widget: always on the small one (it has no lyrics), and on the medium and large
    /// ones when there are no lyrics to show.
    func usesCover(family: WidgetFamily) -> Bool {
        track != nil && (family == .systemSmall || !hasSyncedLyrics)
    }
}

extension TrackEntry {
    /// One entry for the current track, with no lyrics. Used by the widgets that never show them.
    static func current(at now: Date) -> TrackEntry {
        guard let track = Store.readNowPlaying(), track.state != .stopped else { return .nothing(at: now) }
        let art = track.artFile.flatMap { NSImage(contentsOf: TidelinePaths.artFile(named: $0)) }
        return TrackEntry(date: now, track: track, art: art, lyrics: .empty, hasSyncedLyrics: false, lyricsEnabled: false)
    }
}

/// For the 2x2 widget with no lyrics: one entry per change, not one per lyric line.
struct MiniProvider: TimelineProvider {
    func placeholder(in context: Context) -> TrackEntry { .sample }

    func getSnapshot(in context: Context, completion: @escaping (TrackEntry) -> Void) {
        completion(context.isPreview ? .sample : .current(at: Date()))
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<TrackEntry>) -> Void) {
        let now = Date()
        let entry = TrackEntry.current(at: now)
        if let track = entry.track, track.state == .playing {
            let end = max(track.progressEnd.addingTimeInterval(2), now.addingTimeInterval(60))
            completion(Timeline(entries: [entry], policy: .after(end)))
        } else {
            completion(Timeline(entries: [entry], policy: .never))
        }
    }
}

struct Provider: TimelineProvider {
    func placeholder(in context: Context) -> TrackEntry { .sample }

    func getSnapshot(in context: Context, completion: @escaping (TrackEntry) -> Void) {
        completion(context.isPreview ? .sample : entries(now: Date()).first ?? .nothing(at: Date()))
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<TrackEntry>) -> Void) {
        let now = Date()
        let all = entries(now: now)
        if let track = Store.readNowPlaying(), track.state == .playing {
            // Reload when the track should have ended. The host also reloads on every Spotify event.
            let end = max(track.progressEnd.addingTimeInterval(2), now.addingTimeInterval(60))
            completion(Timeline(entries: all, policy: .after(end)))
        } else {
            completion(Timeline(entries: all, policy: .never))
        }
    }

    private func entries(now: Date) -> [TrackEntry] {
        guard let track = Store.readNowPlaying(), track.state != .stopped else { return [.nothing(at: now)] }
        let enabled = Store.readSettings().lyricsEnabled
        let lyrics = enabled ? Store.readLyrics() : nil
        let art = track.artFile.flatMap { NSImage(contentsOf: TidelinePaths.artFile(named: $0)) }
        let usable = (lyrics?.synced == true && lyrics?.trackID == track.trackID) ? lyrics?.lines ?? [] : []
        return TimelinePlanner.plan(now: now, track: track, lyrics: lyrics).map { step in
            TrackEntry(date: step.date, track: track, art: art,
                       lyrics: LyricTimeline.window(lines: usable, index: step.lineIndex, next: 3),
                       hasSyncedLyrics: !usable.isEmpty, lyricsEnabled: enabled)
        }
    }
}
