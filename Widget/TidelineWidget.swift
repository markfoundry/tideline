import SwiftUI
import WidgetKit

struct NowPlayingWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "TidelineNowPlaying", provider: Provider()) { entry in
            EntryView(entry: entry)
                .containerBackground(for: .widget) { Backdrop(art: entry.art) }
        }
        .configurationDisplayName("Now Playing")
        .description("The Spotify track, controls and lyrics.")
        .supportedFamilies([.systemSmall, .systemMedium, .systemLarge])
        .contentMarginsDisabled()
    }
}

@main
struct TidelineWidgets: WidgetBundle {
    var body: some Widget { NowPlayingWidget() }
}
