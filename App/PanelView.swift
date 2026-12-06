import SwiftUI
import TidelineCore
import TidelineUI

private func clock(_ ms: Int) -> String {
    let total = max(ms, 0) / 1000
    return String(format: "%d:%02d", total / 60, total % 60)
}

/// The companion lyrics panel: live, line-by-line synced lyrics, which a widget cannot do.
/// Colours, backdrop, art, buttons and type come from TidelineUI so it matches the widget.
struct PanelView: View {
    @ObservedObject var model: PlaybackModel
    @Environment(\.colorScheme) private var scheme

    static let size = CGSize(width: 364, height: 440)
    private var palette: GlassPalette { GlassPalette(scheme) }

    var body: some View {
        Group {
            if let track = model.nowPlaying {
                VStack(alignment: .leading, spacing: 10) {
                    header(track)
                    LyricsArea(model: model, track: track, palette: palette)
                    progress(track)
                    controls(track)
                }
                .padding(18)
            } else {
                emptyState
            }
        }
        .frame(width: Self.size.width, height: Self.size.height)
        .foregroundStyle(palette.fg)
        // A background never changes the layout size (see GlassBackdrop).
        .background { GlassBackdrop(art: model.art) }
        .clipped()
    }

    /// Clicking the art or title opens Spotify. The lyrics switch sits beside the source tag.
    private func header(_ track: NowPlaying) -> some View {
        HStack(spacing: 12) {
            Button(action: SpotifyClient.openApp) {
                HStack(spacing: 12) {
                    ArtworkImage(art: model.art, size: 46, radius: 11)
                    TrackTitleBlock(title: track.title, artist: track.artist, palette: palette)
                    Spacer(minLength: 0)
                }
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .help("Open Spotify")
            .accessibilityHint("Opens Spotify")
            SourceTag(palette: palette)
            Button { model.setLyricsEnabled(!model.lyricsEnabled) } label: {
                LyricsToggleFace(enabled: model.lyricsEnabled, palette: palette)
            }
            .buttonStyle(.plain)
            .help(model.lyricsEnabled ? "Turn lyrics off" : "Turn lyrics on")
        }
    }

    private func progress(_ track: NowPlaying) -> some View {
        TimelineView(.animation(minimumInterval: 0.5, paused: track.state != .playing)) { context in
            VStack(spacing: 4) {
                GlassProgressBar(fraction: track.fraction(at: context.date), palette: palette)
                HStack {
                    Text(clock(track.positionMs(at: context.date)))
                    Spacer()
                    Text("-" + clock(track.durationMs - track.positionMs(at: context.date)))
                }
                .font(.system(size: 10.5).monospacedDigit()).foregroundStyle(palette.fg2)
            }
        }
    }

    private func controls(_ track: NowPlaying) -> some View {
        HStack(spacing: 24) {
            Button { model.skip("previous track") } label: { Image(systemName: "backward.fill").font(.system(size: 17)) }
                .accessibilityLabel("Previous track")
            Button { model.togglePlayPause() } label: {
                PlayFace(playing: track.state == .playing, palette: palette)
            }
            Button { model.skip("next track") } label: { Image(systemName: "forward.fill").font(.system(size: 17)) }
                .accessibilityLabel("Next track")
        }
        .buttonStyle(.plain)
        .foregroundStyle(palette.fg)
        .frame(maxWidth: .infinity)
    }

    private var emptyState: some View {
        VStack(spacing: 8) {
            Image(systemName: model.accessDenied ? "lock.fill" : "music.note").font(.system(size: 30))
            Text(model.accessDenied ? "Allow Tideline to control Spotify" : "Nothing playing").font(.headline)
            Text(model.accessDenied
                 ? "System Settings > Privacy & Security > Automation > Tideline > Spotify"
                 : "Play something in Spotify.")
                .font(.caption).foregroundStyle(palette.fg2).multilineTextAlignment(.center)
            if !model.accessDenied {
                Button("Open Spotify", action: SpotifyClient.openApp).padding(.top, 4)
            }
        }
        .padding(30)
    }
}

/// Synced lyrics, plain lyrics, or (when there are none) the cover art, cross-fading between them.
private struct LyricsArea: View {
    @ObservedObject var model: PlaybackModel
    let track: NowPlaying
    let palette: GlassPalette

    private enum Mode: Equatable {
        case synced, plain, cover(String)
    }

    private var mode: Mode {
        let display = LyricsDisplay.resolve(enabled: model.lyricsEnabled, lyrics: model.lyrics, failed: model.lyricsFailed)
        switch display {
        case .synced: return .synced
        case .plain: return .plain
        default: return .cover(display.caption ?? "")
        }
    }

    var body: some View {
        ZStack {
            switch mode {
            case .synced:
                SyncedLyrics(lines: model.lyrics?.lines ?? [], track: track, palette: palette) { model.seek(toMs: $0) }
                    .id(model.lyrics?.trackID)
                    .transition(.opacity)
            case .plain: plain(model.lyrics?.lines ?? []).transition(.opacity)
            case .cover(let caption): cover(caption).transition(.opacity)
            }
        }
        .animation(.easeInOut(duration: 0.4), value: mode)
        .frame(maxHeight: .infinity)
    }

    private func cover(_ caption: String) -> some View {
        GeometryReader { proxy in
            ArtworkImage(art: model.art, size: min(proxy.size.width, proxy.size.height), radius: 22)
                .overlay(alignment: .bottomLeading) {
                    Text(caption).font(.system(size: 11, weight: .semibold)).foregroundStyle(.white)
                        .padding(.horizontal, 10).padding(.vertical, 4)
                        .background(.black.opacity(0.3), in: Capsule())
                        .padding(12)
                }
                .frame(width: proxy.size.width, height: proxy.size.height)
        }
    }

    private func plain(_ lines: [LyricLine]) -> some View {
        ScrollView(showsIndicators: false) {
            VStack(alignment: .leading, spacing: 8) {
                ForEach(lines.indices, id: \.self) { index in
                    Text(lines[index].text)
                        .font(.system(size: GlassType.lyricOther + 1, weight: .semibold)).foregroundStyle(palette.fg2)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
    }
}

private struct RowHeights: PreferenceKey {
    static var defaultValue: [Int: CGFloat] = [:]
    static func reduce(value: inout [Int: CGFloat], nextValue: () -> [Int: CGFloat]) {
        value.merge(nextValue()) { $1 }
    }
}

/// Karaoke-style lyrics. All lines sit in one column that is moved by exactly the amount that puts the
/// current line in the middle, with one animation, so the old line eases up and the next one arrives.
///
/// Earlier versions rebuilt a ScrollView on a timer and resized the text, which read as every line being
/// repainted. Now a clock only works out WHICH line is current; the view updates (and animates) only
/// when that index changes.
private struct SyncedLyrics: View {
    let lines: [LyricLine]
    let track: NowPlaying
    let palette: GlassPalette
    let onSeek: (Int) -> Void

    @State private var current: Int?
    @State private var heights: [Int: CGFloat] = [:]
    @State private var animate = false
    private let spacing: CGFloat = 14
    private var measured: Bool { heights.count == lines.count }

    var body: some View {
        GeometryReader { proxy in
            VStack(alignment: .leading, spacing: spacing) {
                ForEach(lines.indices, id: \.self) { index in row(index) }
            }
            .frame(width: proxy.size.width, alignment: .topLeading)
            .offset(y: offset(in: proxy.size.height))
            .opacity(measured ? 1 : 0)
            .animation(animate ? .easeInOut(duration: 0.6) : nil, value: current)
            .animation(.easeIn(duration: 0.3), value: measured)
        }
        .clipped()
        .mask(LinearGradient(stops: [
            .init(color: .clear, location: 0), .init(color: .black, location: 0.2),
            .init(color: .black, location: 0.8), .init(color: .clear, location: 1),
        ], startPoint: .top, endPoint: .bottom))
        .onPreferenceChange(RowHeights.self) { heights = $0 }
        .background { clock }
        .onAppear { DispatchQueue.main.async { animate = true } }
    }

    /// Polls cheaply, but only writes `current` when the line actually changes.
    private var clock: some View {
        TimelineView(.animation(minimumInterval: 0.15, paused: track.state != .playing)) { context in
            Color.clear.onChange(of: index(at: context.date), initial: true) { _, new in current = new }
        }
    }

    private func index(at date: Date) -> Int? {
        LyricTimeline.currentIndex(in: lines, at: track.positionMs(at: date) + LyricTimeline.displayLeadMs)
    }

    private func offset(in height: CGFloat) -> CGFloat {
        guard measured else { return 0 }
        guard let current else { return height * 0.55 }
        var top: CGFloat = 0
        for index in 0..<current { top += (heights[index] ?? 0) + spacing }
        return height / 2 - (top + (heights[current] ?? 0) / 2)
    }

    /// One font size for every line. The current line is scaled and brightened, never resized, so moving
    /// to the next line does not re-flow the text. Lines dim with distance, like Apple Music.
    private func row(_ index: Int) -> some View {
        let isCurrent = index == current
        let distance = current.map { abs(index - $0) } ?? index + 1
        return Button { onSeek(lines[index].startMs) } label: {
            Text(lines[index].text.isEmpty ? "♪" : lines[index].text)
                .font(.system(size: GlassType.panelLine, weight: .bold))
                .foregroundStyle(isCurrent ? palette.fg : palette.fg2)
                .opacity(isCurrent ? 1 : max(0.3, 0.75 - 0.15 * Double(distance)))
                .scaleEffect(isCurrent ? 1.1 : 1, anchor: .leading)
                .multilineTextAlignment(.leading)
                .padding(.trailing, 34)
                .frame(maxWidth: .infinity, alignment: .leading)
        }
        .buttonStyle(.plain)
        .accessibilityHint("Jumps to this line")
        .background(GeometryReader { proxy in
            Color.clear.preference(key: RowHeights.self, value: [index: proxy.size.height])
        })
    }
}
