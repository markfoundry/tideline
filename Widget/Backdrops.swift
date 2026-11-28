import SwiftUI
import TidelineCore
import TidelineUI
import WidgetKit

// MARK: background

struct WidgetBackdrop: View {
    let entry: TrackEntry
    @Environment(\.widgetFamily) private var family
    @Environment(\.widgetRenderingMode) private var mode

    var body: some View {
        Backdrop(entry: entry, family: family, mode: mode)
    }
}

struct Backdrop: View {
    let entry: TrackEntry
    let family: WidgetFamily
    let mode: WidgetRenderingMode

    var body: some View {
        if mode != .fullColor {
            Color.clear
        } else if entry.usesCover(family: family) {
            CoverBackdrop(art: entry.art, bottomScrim: family == .systemSmall ? CoverBackdrop.lightScrim : 0.8)
        } else {
            GlassBackdrop(art: entry.art)
        }
    }
}

/// Sharp cover art filling the whole widget with a scrim for the text. Used when there are no lyrics.
struct CoverBackdrop: View {
    let art: NSImage?
    /// How dark the bottom edge gets. The small widgets use a light one so the cover reads right to the edges.
    var bottomScrim: Double = 0.8

    static let lightScrim = 0.5

    var body: some View {
        GeometryReader { proxy in
            ZStack {
                if let art {
                    Image(nsImage: art).resizable().scaledToFill()
                        .frame(width: proxy.size.width, height: proxy.size.height)
                } else {
                    LinearGradient(colors: [.orange, .pink, .indigo], startPoint: .topLeading, endPoint: .bottomTrailing)
                }
                LinearGradient(stops: [
                    .init(color: .black.opacity(bottomScrim < 0.8 ? 0.12 : 0.28), location: 0),
                    .init(color: .clear, location: 0.32),
                    .init(color: .black.opacity(bottomScrim), location: 1),
                ], startPoint: .top, endPoint: .bottom)
            }
            .frame(width: proxy.size.width, height: proxy.size.height)
            .clipped()
        }
    }
}

// MARK: the 2x2 widget without lyrics

struct MiniBackdrop: View {
    let entry: TrackEntry
    let mode: WidgetRenderingMode

    var body: some View {
        if mode == .fullColor { CoverBackdrop(art: entry.art, bottomScrim: CoverBackdrop.lightScrim) } else { Color.clear }
    }
}

struct MiniWidgetBackdrop: View {
    let entry: TrackEntry
    @Environment(\.widgetRenderingMode) private var mode

    var body: some View {
        MiniBackdrop(entry: entry, mode: mode)
    }
}
