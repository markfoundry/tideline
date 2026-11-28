import AppIntents
import TidelineCore

// Widget buttons run in the sandboxed extension, which cannot script Spotify.
// They tell the host app (a Darwin notification) and the host does the AppleScript.
//
// Play/pause also flips the state in now.json itself, before returning. WidgetKit reloads the timeline
// the moment perform() returns, and without this that reload showed the OLD state until the host had
// round-tripped through Spotify, which took a second or two.

struct PlayPauseIntent: AppIntent {
    static var title: LocalizedStringResource = "Play or pause"
    func perform() async throws -> some IntentResult {
        Store.togglePlayPause()
        DarwinCommand.playPause.post()
        return .result()
    }
}

/// Flips the lyrics switch in settings.json before returning (so the reload that follows already shows it), then tells
/// the host to start or stop fetching lyrics.
struct ToggleLyricsIntent: AppIntent {
    static var title: LocalizedStringResource = "Turn lyrics on or off"
    func perform() async throws -> some IntentResult {
        Store.toggleLyrics()
        DarwinCommand.lyrics.post()
        return .result()
    }
}

struct NextTrackIntent: AppIntent {
    static var title: LocalizedStringResource = "Next track"
    func perform() async throws -> some IntentResult {
        DarwinCommand.next.post()
        return .result()
    }
}

struct PreviousTrackIntent: AppIntent {
    static var title: LocalizedStringResource = "Previous track"
    func perform() async throws -> some IntentResult {
        DarwinCommand.previous.post()
        return .result()
    }
}
