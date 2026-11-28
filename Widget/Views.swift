import AppIntents
import SwiftUI
import TidelineCore
import TidelineUI
import WidgetKit

private func clock(_ ms: Int) -> String {
    let total = max(ms, 0) / 1000
    return String(format: "%d:%02d", total / 60, total % 60)
}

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
            CoverBackdrop(art: entry.art)
        } else {
            GlassBackdrop(art: entry.art)
        }
    }
}

/// Sharp cover art filling the whole widget with a scrim for the text. Used when there are no lyrics.
private struct CoverBackdrop: View {
    let art: NSImage?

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
                    .init(color: .black.opacity(0.28), location: 0),
                    .init(color: .clear, location: 0.32),
                    .init(color: .black.opacity(0.8), location: 1),
                ], startPoint: .top, endPoint: .bottom)
            }
            .frame(width: proxy.size.width, height: proxy.size.height)
            .clipped()
        }
    }
}

// MARK: pieces

/// Progress that moves by itself while playing (a system timer, no reloads) and holds still when paused.
private struct ProgressBlock: View {
    let track: NowPlaying
    let palette: GlassPalette
    var showTimes = true

    var body: some View {
        VStack(spacing: 4) {
            if track.state == .playing {
                ProgressView(timerInterval: track.progressStart...track.progressEnd, countsDown: false) {
                    EmptyView()
                } currentValueLabel: {
                    EmptyView()
                }
                .progressViewStyle(.linear).tint(palette.fg)
                if showTimes {
                    HStack {
                        let range = track.progressStart...track.progressEnd
                        Text(timerInterval: range, pauseTime: nil, countsDown: false, showsHours: false)
                            .frame(width: 40, alignment: .leading)
                        Spacer()
                        HStack(spacing: 0) {
                            Text("-")
                            Text(timerInterval: range, pauseTime: nil, countsDown: true, showsHours: false)
                                .frame(width: 30, alignment: .trailing)
                        }
                    }
                    .font(.system(size: 10.5).monospacedDigit()).foregroundStyle(palette.fg2)
                }
            } else {
                GlassProgressBar(fraction: track.fraction(at: Date()), palette: palette)
                if showTimes {
                    HStack {
                        Text(clock(track.positionMs))
                        Spacer()
                        Text("-" + clock(track.durationMs - track.positionMs))
                    }
                    .font(.system(size: 10.5).monospacedDigit()).foregroundStyle(palette.fg2)
                }
            }
        }
    }
}

private struct PlayButton: View {
    let playing: Bool
    let palette: GlassPalette
    var diameter: CGFloat = 42
    var filled = true

    var body: some View {
        Button(intent: PlayPauseIntent()) {
            PlayFace(playing: playing, palette: palette, diameter: diameter, filled: filled)
        }
        .buttonStyle(.plain)
    }
}

/// The lyrics switch. A tap runs the intent, which flips the setting and reloads the widget.
private struct LyricsToggleButton: View {
    let enabled: Bool
    let palette: GlassPalette

    var body: some View {
        Button(intent: ToggleLyricsIntent()) {
            LyricsToggleFace(enabled: enabled, palette: palette)
        }
        .buttonStyle(.plain)
    }
}

private struct Controls: View {
    let playing: Bool
    let palette: GlassPalette

    var body: some View {
        HStack(spacing: 24) {
            Button(intent: PreviousTrackIntent()) { Image(systemName: "backward.fill").font(.system(size: 17)) }
            PlayButton(playing: playing, palette: palette)
            Button(intent: NextTrackIntent()) { Image(systemName: "forward.fill").font(.system(size: 17)) }
        }
        .buttonStyle(.plain)
        .foregroundStyle(palette.fg)
        .frame(maxWidth: .infinity)
    }
}

/// Frosted pill holding the three controls, for layouts that sit on cover art.
private struct ControlPill: View {
    let playing: Bool
    let palette: GlassPalette

    var body: some View {
        HStack(spacing: 14) {
            Button(intent: PreviousTrackIntent()) { Image(systemName: "backward.fill").font(.system(size: 15)) }
            PlayButton(playing: playing, palette: palette, diameter: 36)
            Button(intent: NextTrackIntent()) { Image(systemName: "forward.fill").font(.system(size: 15)) }
        }
        .buttonStyle(.plain)
        .foregroundStyle(palette.fg)
        .padding(.horizontal, 12).padding(.vertical, 6)
        .background(.ultraThinMaterial, in: Capsule())
    }
}

private struct Chip: View {
    let text: String

    var body: some View {
        Text(text).font(.system(size: 10.5, weight: .semibold)).foregroundStyle(.white)
            .padding(.horizontal, 9).padding(.vertical, 3)
            .background(.black.opacity(0.28), in: Capsule())
    }
}

// MARK: layouts with lyrics (glass)

private struct SmallView: View {
    let entry: TrackEntry
    let track: NowPlaying
    let palette: GlassPalette

    var body: some View {
        VStack(alignment: .leading) {
            HStack(alignment: .top) {
                ArtworkImage(art: entry.art, size: 56, radius: 13)
                Spacer(minLength: 0)
                SourceTag(palette: palette)
            }
            Spacer(minLength: 0)
            HStack(alignment: .bottom, spacing: 6) {
                TrackTitleBlock(title: track.title, artist: track.artist, palette: palette)
                Spacer(minLength: 0)
                PlayButton(playing: track.state == .playing, palette: palette, diameter: 36, filled: false)
            }
        }
        .padding(14)
    }
}

private struct MediumView: View {
    let entry: TrackEntry
    let track: NowPlaying
    let palette: GlassPalette

    var body: some View {
        HStack(spacing: 14) {
            ArtworkImage(art: entry.art, size: 142, radius: 17)
            VStack(alignment: .leading, spacing: 0) {
                HStack(alignment: .top, spacing: 6) {
                    TrackTitleBlock(title: track.title, artist: track.artist, palette: palette)
                    Spacer(minLength: 0)
                    LyricsToggleButton(enabled: entry.lyricsEnabled, palette: palette)
                }
                let line = entry.lyrics.current ?? track.album
                Text(line)
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundStyle(entry.lyrics.current == nil ? palette.fg2 : palette.fg)
                    .lineLimit(1).padding(.top, 6)
                    .id(line).transition(.push(from: .bottom).combined(with: .opacity))
                Spacer(minLength: 4)
                ProgressBlock(track: track, palette: palette)
                Controls(playing: track.state == .playing, palette: palette).padding(.top, 6)
            }
        }
        .padding(14)
    }
}

private struct LargeView: View {
    let entry: TrackEntry
    let track: NowPlaying
    let palette: GlassPalette

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            HStack(alignment: .top, spacing: 13) {
                ArtworkImage(art: entry.art, size: 78, radius: 15)
                TrackTitleBlock(title: track.title, artist: track.artist, album: track.album, palette: palette, titleSize: 17)
                Spacer(minLength: 0)
                VStack(alignment: .trailing, spacing: 6) {
                    SourceTag(palette: palette)
                    LyricsToggleButton(enabled: entry.lyricsEnabled, palette: palette)
                }
            }
            lyricsBlock.frame(maxHeight: .infinity)
            ProgressBlock(track: track, palette: palette)
            Controls(playing: track.state == .playing, palette: palette).padding(.top, 12)
        }
        .padding(16)
    }

    /// Rows keep their identity (the line's index) from entry to entry, so when the song moves on the
    /// existing lines can slide up and the new line can arrive from below. Lines dim with distance from
    /// the current one and the block fades out at both ends, so it never butts against the title or the
    /// progress bar.
    private var lyricsBlock: some View {
        let center = entry.lyrics.currentIndex ?? -1
        return VStack(alignment: .leading, spacing: 8) {
            ForEach(entry.lyrics.rows) { row in
                Text(row.text)
                    .font(.system(size: row.isCurrent ? GlassType.lyricCurrent : GlassType.lyricOther,
                                  weight: row.isCurrent ? .bold : .semibold))
                    .foregroundStyle(row.isCurrent ? palette.fg : palette.fg2)
                    .opacity(row.isCurrent ? 1 : max(0.35, 0.85 - 0.2 * Double(abs(row.id - center))))
                    .lineLimit(row.isCurrent ? 2 : 1)
                    .transition(.asymmetric(insertion: .move(edge: .bottom).combined(with: .opacity),
                                            removal: .move(edge: .top).combined(with: .opacity)))
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.vertical, 10)
        .mask(LinearGradient(stops: [
            .init(color: .black.opacity(0.12), location: 0),
            .init(color: .black, location: 0.26),
            .init(color: .black, location: 0.72),
            .init(color: .black.opacity(0.1), location: 1),
        ], startPoint: .top, endPoint: .bottom))
        .animation(.easeInOut(duration: 0.5), value: entry.lyrics.currentIndex)
    }
}

// MARK: layouts on cover art (no lyrics)

private struct CoverMedium: View {
    let track: NowPlaying
    let palette: GlassPalette
    let lyricsEnabled: Bool

    var body: some View {
        VStack(alignment: .leading) {
            HStack {
                Chip(text: "Spotify")
                Spacer()
                if lyricsEnabled { Chip(text: "No lyrics") }
                LyricsToggleButton(enabled: lyricsEnabled, palette: palette)
            }
            Spacer(minLength: 0)
            HStack(alignment: .bottom, spacing: 10) {
                TrackTitleBlock(title: track.title, artist: track.artist, palette: palette, titleSize: 18)
                Spacer(minLength: 0)
                ControlPill(playing: track.state == .playing, palette: palette)
            }
            ProgressBlock(track: track, palette: palette, showTimes: false).padding(.top, 8)
        }
        .padding(14)
    }
}

private struct CoverLarge: View {
    let track: NowPlaying
    let palette: GlassPalette
    let lyricsEnabled: Bool

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            HStack {
                Chip(text: "Spotify")
                Spacer()
                if lyricsEnabled { Chip(text: "No lyrics") }
                LyricsToggleButton(enabled: lyricsEnabled, palette: palette)
            }
            Spacer(minLength: 0)
            TrackTitleBlock(title: track.title, artist: track.artist, album: track.album, palette: palette, titleSize: 22)
            ProgressBlock(track: track, palette: palette).padding(.top, 12)
            Controls(playing: track.state == .playing, palette: palette).padding(.top, 12)
        }
        .padding(16)
    }
}

private struct NothingPlaying: View {
    let palette: GlassPalette

    var body: some View {
        VStack(spacing: 6) {
            Image(systemName: "music.note").font(.system(size: 26))
            Text("Nothing playing").font(.system(size: 13, weight: .semibold))
            Text("Open Spotify").font(.system(size: 11)).foregroundStyle(palette.fg2)
        }
        .foregroundStyle(palette.fg)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }
}

// MARK: router

/// Picks the layout for a family. Split from `EntryView` so the preview tool can pass the environment explicitly.
struct EntryContent: View {
    let entry: TrackEntry
    let family: WidgetFamily
    let mode: WidgetRenderingMode
    let scheme: ColorScheme

    var body: some View {
        let palette = GlassPalette(scheme)
        if let track = entry.track {
            if entry.usesCover(family: family) && mode == .fullColor {
                // Text sits straight on the art, so it is always white.
                let onArt = GlassPalette.onArt
                if family == .systemLarge {
                    CoverLarge(track: track, palette: onArt, lyricsEnabled: entry.lyricsEnabled).transition(.opacity)
                } else {
                    CoverMedium(track: track, palette: onArt, lyricsEnabled: entry.lyricsEnabled).transition(.opacity)
                }
            } else {
                switch family {
                case .systemSmall: SmallView(entry: entry, track: track, palette: palette)
                case .systemLarge: LargeView(entry: entry, track: track, palette: palette)
                default: MediumView(entry: entry, track: track, palette: palette)
                }
            }
        } else {
            NothingPlaying(palette: palette)
        }
    }
}

struct EntryView: View {
    let entry: TrackEntry
    @Environment(\.widgetFamily) private var family
    @Environment(\.widgetRenderingMode) private var mode
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        EntryContent(entry: entry, family: family, mode: mode, scheme: scheme)
            .widgetURL(openSpotifyURL)
    }

    /// A tap anywhere outside the buttons. WidgetKit hands the URL to Tideline, which opens Spotify.
    private var openSpotifyURL: URL? { URL(string: "tideline://open-spotify") }
}
