import SwiftUI
import TidelineCore
import TidelineUI
import WidgetKit

/// Cover art full bleed, then title, artist, progress and the three controls. No lyrics, no lyrics switch.
struct MiniContent: View {
    let entry: TrackEntry
    let mode: WidgetRenderingMode
    let scheme: ColorScheme

    var body: some View {
        if let track = entry.track {
            // Text sits straight on the art in full colour, so it is white; tinted modes use the system palette.
            let palette = mode == .fullColor ? GlassPalette.onArt : GlassPalette(scheme)
            VStack(alignment: .leading, spacing: 0) {
                Spacer(minLength: 0)
                TrackTitleBlock(title: track.title, artist: track.artist, palette: palette, titleSize: 14)
                    .shadow(color: .black.opacity(0.35), radius: 2, y: 1)
                ProgressBlock(track: track, palette: palette, showTimes: false).padding(.top, 8)
                ControlPill(playing: track.state == .playing, palette: palette)
                    .frame(maxWidth: .infinity)
                    .padding(.top, 8)
            }
            .padding(12)
        } else {
            NothingPlaying(palette: GlassPalette(scheme))
        }
    }
}

struct MiniEntryView: View {
    let entry: TrackEntry
    @Environment(\.widgetRenderingMode) private var mode
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        MiniContent(entry: entry, mode: mode, scheme: scheme)
            .widgetURL(URL(string: "tideline://open-spotify"))
    }
}
