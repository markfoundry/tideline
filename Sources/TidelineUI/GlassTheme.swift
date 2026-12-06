import AppKit
import SwiftUI

/// Colours for the glass look. The widget and the lyrics panel both read from here.
public struct GlassPalette {
    public let fg: Color
    public let fg2: Color
    public let veil: Color
    public let chip: Color
    /// Icon colour on a filled `fg` circle.
    public let onFg: Color

    public init(_ scheme: ColorScheme) {
        let ink = Color(red: 0.11, green: 0.09, blue: 0.19)
        if scheme == .dark {
            fg = .white
            fg2 = .white.opacity(0.68)
            veil = Color(red: 0.09, green: 0.07, blue: 0.2).opacity(0.44)
            chip = .white.opacity(0.22)
            onFg = ink
        } else {
            fg = ink
            fg2 = ink.opacity(0.62)
            veil = .white.opacity(0.48)
            chip = ink.opacity(0.1)
            onFg = .white
        }
    }

    /// White-on-art palette for layouts that put text straight on cover art.
    public static let onArt = GlassPalette(.dark)
}

public enum GlassStyle {
    public static let blurRadius: CGFloat = 32
    public static let saturation = 1.35
    /// Hides the soft edges the blur leaves around the image.
    public static let artScale: CGFloat = 1.3
}

/// Blurred album art under a tinted veil. Sized from the space it is given, never from the image,
/// because an oversized image in a layout widens the whole view.
public struct GlassBackdrop: View {
    public let art: NSImage?
    @Environment(\.colorScheme) private var scheme

    public init(art: NSImage?) {
        self.art = art
    }

    public var body: some View {
        GeometryReader { proxy in
            ZStack {
                if let art {
                    Image(nsImage: art).resizable().scaledToFill()
                        .frame(width: proxy.size.width, height: proxy.size.height)
                        .scaleEffect(GlassStyle.artScale)
                        .blur(radius: GlassStyle.blurRadius)
                        .saturation(GlassStyle.saturation)
                } else {
                    LinearGradient(colors: [.indigo, .purple], startPoint: .topLeading, endPoint: .bottomTrailing)
                }
                Rectangle().fill(GlassPalette(scheme).veil)
            }
            .frame(width: proxy.size.width, height: proxy.size.height)
            .clipped()
        }
    }
}

/// Album art with rounded corners, or a gradient and a note when there is none.
public struct ArtworkImage: View {
    public let art: NSImage?
    public let size: CGFloat
    public let radius: CGFloat

    public init(art: NSImage?, size: CGFloat, radius: CGFloat) {
        self.art = art
        self.size = size
        self.radius = radius
    }

    public var body: some View {
        Group {
            if let art {
                Image(nsImage: art).resizable().scaledToFill()
            } else {
                ZStack {
                    LinearGradient(colors: [.orange, .pink, .indigo], startPoint: .topLeading, endPoint: .bottomTrailing)
                    Image(systemName: "music.note").font(.system(size: size * 0.4)).foregroundStyle(.white.opacity(0.85))
                }
            }
        }
        .frame(width: size, height: size)
        .clipShape(RoundedRectangle(cornerRadius: radius, style: .continuous))
    }
}

public struct SourceTag: View {
    public let palette: GlassPalette

    public init(palette: GlassPalette) {
        self.palette = palette
    }

    public var body: some View {
        HStack(spacing: 5) {
            Circle().fill(Color(red: 0.12, green: 0.84, blue: 0.38)).frame(width: 6, height: 6)
            Text("Spotify").font(.system(size: 10.5, weight: .semibold)).foregroundStyle(palette.fg)
        }
    }
}

/// Title, artist and optionally album, with the same sizes everywhere.
public struct TrackTitleBlock: View {
    public let title: String
    public let artist: String
    public let album: String?
    public let palette: GlassPalette
    public let titleSize: CGFloat

    public init(title: String, artist: String, album: String? = nil, palette: GlassPalette, titleSize: CGFloat = 14.5) {
        self.title = title
        self.artist = artist
        self.album = album
        self.palette = palette
        self.titleSize = titleSize
    }

    public var body: some View {
        VStack(alignment: .leading, spacing: 1) {
            Text(title).font(.system(size: titleSize, weight: .semibold)).foregroundStyle(palette.fg).lineLimit(1)
            Text(artist).font(.system(size: 12)).foregroundStyle(palette.fg2).lineLimit(1)
            if let album {
                Text(album).font(.system(size: 12)).foregroundStyle(palette.fg2).opacity(0.8).lineLimit(1)
            }
        }
    }
}

/// The round play/pause face used by the widget buttons and the panel buttons.
public struct PlayFace: View {
    public let playing: Bool
    public let palette: GlassPalette
    public let diameter: CGFloat
    public let filled: Bool

    public init(playing: Bool, palette: GlassPalette, diameter: CGFloat = 42, filled: Bool = true) {
        self.playing = playing
        self.palette = palette
        self.diameter = diameter
        self.filled = filled
    }

    public var body: some View {
        Image(systemName: playing ? "pause.fill" : "play.fill")
            .font(.system(size: diameter * 0.42, weight: .semibold))
            .frame(width: diameter, height: diameter)
            .foregroundStyle(filled ? palette.onFg : palette.fg)
            .background(Circle().fill(filled ? palette.fg : palette.chip))
            .accessibilityLabel(playing ? "Pause" : "Play")
    }
}

/// The lyrics switch: a filled speech bubble when lyrics are on, an outline when off. The icon changes, not only the
/// colour, so the state reads without relying on colour.
public struct LyricsToggleFace: View {
    public let enabled: Bool
    public let palette: GlassPalette
    public let size: CGFloat

    public init(enabled: Bool, palette: GlassPalette, size: CGFloat = 28) {
        self.enabled = enabled
        self.palette = palette
        self.size = size
    }

    public var body: some View {
        Image(systemName: enabled ? "quote.bubble.fill" : "quote.bubble")
            .font(.system(size: size * 0.5, weight: .semibold))
            .frame(width: size, height: size)
            .foregroundStyle(enabled ? palette.fg : palette.fg2)
            .background(Circle().fill(enabled ? palette.chip : Color.clear))
            .overlay(Circle().strokeBorder(palette.fg2.opacity(enabled ? 0 : 0.55), lineWidth: 1))
            .contentShape(Circle())
            .accessibilityLabel(enabled ? "Turn lyrics off" : "Turn lyrics on")
    }
}

/// A thin static progress bar for the panel (the widget uses a system timer bar).
public struct GlassProgressBar: View {
    public let fraction: Double
    public let palette: GlassPalette

    public init(fraction: Double, palette: GlassPalette) {
        self.fraction = fraction
        self.palette = palette
    }

    public var body: some View {
        GeometryReader { proxy in
            ZStack(alignment: .leading) {
                Capsule().fill(palette.chip)
                Capsule().fill(palette.fg).frame(width: proxy.size.width * min(max(fraction, 0), 1))
            }
        }
        .frame(height: 4)
    }
}

public enum GlassType {
    public static let lyricOther: CGFloat = 15
    public static let lyricCurrent: CGFloat = 20
    /// Every line in the panel; the current one is scaled up rather than resized.
    public static let panelLine: CGFloat = 18
}
