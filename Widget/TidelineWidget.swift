import SwiftUI
import WidgetKit

struct NowPlayingWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "TidelineNowPlaying", provider: Provider()) { entry in
            EntryView(entry: entry)
                .containerBackground(for: .widget) { WidgetBackdrop(entry: entry) }
        }
        .configurationDisplayName("Now Playing")
        .description("The Spotify track, controls and lyrics.")
        .supportedFamilies([.systemSmall, .systemMedium, .systemLarge])
        .contentMarginsDisabled()
    }
}

/// The 2x2 with the cover art behind it and the three controls. It never shows lyrics.
struct MiniWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "TidelineMini", provider: MiniProvider()) { entry in
            MiniEntryView(entry: entry)
                .containerBackground(for: .widget) { MiniWidgetBackdrop(entry: entry) }
        }
        .configurationDisplayName("Now Playing Mini")
        .description("Cover art with controls. No lyrics.")
        .supportedFamilies([.systemSmall])
        .contentMarginsDisabled()
    }
}

@main
struct TidelineWidgets: WidgetBundle {
    var body: some Widget {
        NowPlayingWidget()
        MiniWidget()
    }
}
