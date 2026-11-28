import Foundation

/// User choices the widget and the host app share, kept in `settings.json` next to the other shared files.
public struct TidelineSettings: Codable, Equatable {
    /// Synced lyrics in the widget and the panel. Off: nothing is fetched and the widget shows the cover art.
    public var lyricsEnabled: Bool

    public init(lyricsEnabled: Bool = true) {
        self.lyricsEnabled = lyricsEnabled
    }
}
