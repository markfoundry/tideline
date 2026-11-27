import AppIntents
import SwiftUI
import TidelineCore
import WidgetKit

// MARK: palette

struct Palette {
    let fg: Color
    let fg2: Color
    let veil: Color
    let chip: Color
    let onFg: Color

    init(_ scheme: ColorScheme) {
        if scheme == .dark {
            fg = .white
            fg2 = .white.opacity(0.68)
            veil = Color(red: 0.09, green: 0.07, blue: 0.2).opacity(0.46)
            chip = .white.opacity(0.22)
            onFg = Color(red: 0.12, green: 0.1, blue: 0.23)
        } else {
            fg = Color(red: 0.11, green: 0.09, blue: 0.19)
            fg2 = Color(red: 0.11, green: 0.09, blue: 0.19).opacity(0.62)
            veil = .white.opacity(0.6)
            chip = Color(red: 0.11, green: 0.09, blue: 0.19).opacity(0.1)
            onFg = .white
        }
    }
}

private func clock(_ ms: Int) -> String {
    let total = max(ms, 0) / 1000
    return String(format: "%d:%02d", total / 60, total % 60)
}

// MARK: background

struct Backdrop: View {
    let art: NSImage?
    @Environment(\.colorScheme) private var scheme
    @Environment(\.widgetRenderingMode) private var mode

    var body: some View {
        if mode == .fullColor {
            ZStack {
                if let art {
                    Image(nsImage: art).resizable().scaledToFill().blur(radius: 30).saturation(1.5)
                } else {
                    LinearGradient(colors: [.indigo, .purple], startPoint: .topLeading, endPoint: .bottomTrailing)
                }
                Rectangle().fill(Palette(scheme).veil)
            }
        } else {
            Color.clear
        }
    }
}

// MARK: pieces

private struct Artwork: View {
    let art: NSImage?
    let size: CGFloat
    let radius: CGFloat

    var body: some View {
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

private struct SourceTag: View {
    let palette: Palette

    var body: some View {
        HStack(spacing: 5) {
            Circle().fill(Color(red: 0.12, green: 0.84, blue: 0.38)).frame(width: 6, height: 6)
            Text("Spotify").font(.system(size: 10.5, weight: .semibold)).foregroundStyle(palette.fg)
        }
    }
}

private struct TitleBlock: View {
    let track: NowPlaying
    let palette: Palette
    var titleSize: CGFloat = 14.5
    var showAlbum = false

    var body: some View {
        VStack(alignment: .leading, spacing: 1) {
            Text(track.title).font(.system(size: titleSize, weight: .semibold)).foregroundStyle(palette.fg).lineLimit(1)
            Text(track.artist).font(.system(size: 12)).foregroundStyle(palette.fg2).lineLimit(1)
            if showAlbum {
                Text(track.album).font(.system(size: 12)).foregroundStyle(palette.fg2).opacity(0.8).lineLimit(1)
            }
        }
    }
}

/// Progress that moves by itself while playing (a system timer, no reloads) and holds still when paused.
private struct ProgressBlock: View {
    let track: NowPlaying
    let palette: Palette

    var body: some View {
        VStack(spacing: 4) {
            if track.state == .playing {
                ProgressView(timerInterval: track.progressStart...track.progressEnd, countsDown: false) {
                    EmptyView()
                } currentValueLabel: {
                    EmptyView()
                }
                .progressViewStyle(.linear).tint(palette.fg)
                HStack {
                    Text(timerInterval: track.progressStart...track.progressEnd, pauseTime: nil, countsDown: false, showsHours: false)
                        .frame(width: 40, alignment: .leading)
                    Spacer()
                    HStack(spacing: 0) {
                        Text("-")
                        Text(timerInterval: track.progressStart...track.progressEnd, pauseTime: nil, countsDown: true, showsHours: false)
                            .frame(width: 34, alignment: .trailing)
                    }
                }
                .font(.system(size: 10.5).monospacedDigit()).foregroundStyle(palette.fg2)
            } else {
                ProgressView(value: track.fraction(at: Date())).progressViewStyle(.linear).tint(palette.fg)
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

private struct PlayButton: View {
    let playing: Bool
    let palette: Palette
    var diameter: CGFloat = 42
    var filled = true

    var body: some View {
        Button(intent: PlayPauseIntent()) {
            Image(systemName: playing ? "pause.fill" : "play.fill")
                .font(.system(size: diameter * 0.42, weight: .semibold))
                .frame(width: diameter, height: diameter)
                .foregroundStyle(filled ? palette.onFg : palette.fg)
                .background(Circle().fill(filled ? palette.fg : palette.chip))
        }
        .buttonStyle(.plain)
    }
}

private struct Controls: View {
    let playing: Bool
    let palette: Palette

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

// MARK: sizes

private struct SmallView: View {
    let entry: TrackEntry
    let track: NowPlaying
    let palette: Palette

    var body: some View {
        VStack(alignment: .leading) {
            HStack(alignment: .top) {
                Artwork(art: entry.art, size: 56, radius: 13)
                Spacer(minLength: 0)
                SourceTag(palette: palette)
            }
            Spacer(minLength: 0)
            HStack(alignment: .bottom, spacing: 6) {
                TitleBlock(track: track, palette: palette)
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
    let palette: Palette

    var body: some View {
        HStack(spacing: 14) {
            Artwork(art: entry.art, size: 142, radius: 17)
            VStack(alignment: .leading, spacing: 0) {
                TitleBlock(track: track, palette: palette)
                Text(entry.lyrics.current ?? track.album)
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundStyle(entry.lyrics.current == nil ? palette.fg2 : palette.fg)
                    .lineLimit(1).padding(.top, 6)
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
    let palette: Palette

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            HStack(alignment: .top, spacing: 13) {
                Artwork(art: entry.art, size: 78, radius: 15)
                TitleBlock(track: track, palette: palette, titleSize: 17, showAlbum: true)
                Spacer(minLength: 0)
                SourceTag(palette: palette)
            }
            lyricsBlock.frame(maxHeight: .infinity)
            ProgressBlock(track: track, palette: palette)
            Controls(playing: track.state == .playing, palette: palette).padding(.top, 12)
        }
        .padding(16)
    }

    @ViewBuilder
    private var lyricsBlock: some View {
        if entry.hasSyncedLyrics {
            VStack(alignment: .leading, spacing: 7) {
                if let previous = entry.lyrics.previous { line(previous) }
                if let current = entry.lyrics.current {
                    Text(current).font(.system(size: 20, weight: .bold)).foregroundStyle(palette.fg).lineLimit(2)
                }
                ForEach(Array(entry.lyrics.next.enumerated()), id: \.offset) { _, text in line(text) }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        } else {
            Text("No synced lyrics for this track")
                .font(.system(size: 14, weight: .medium)).foregroundStyle(palette.fg2)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
    }

    private func line(_ text: String) -> some View {
        Text(text).font(.system(size: 15, weight: .semibold)).foregroundStyle(palette.fg2).opacity(0.85).lineLimit(1)
    }
}

private struct NothingPlaying: View {
    let palette: Palette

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

/// Picks the layout for a family. Split from `EntryView` so the preview tool can pass a family explicitly.
struct EntryContent: View {
    let entry: TrackEntry
    let family: WidgetFamily
    let palette: Palette

    var body: some View {
        if let track = entry.track {
            switch family {
            case .systemSmall: SmallView(entry: entry, track: track, palette: palette)
            case .systemLarge: LargeView(entry: entry, track: track, palette: palette)
            default: MediumView(entry: entry, track: track, palette: palette)
            }
        } else {
            NothingPlaying(palette: palette)
        }
    }
}

struct EntryView: View {
    let entry: TrackEntry
    @Environment(\.widgetFamily) private var family
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        EntryContent(entry: entry, family: family, palette: Palette(scheme))
    }
}
