import SwiftUI
import TidelineCore

private func clock(_ ms: Int) -> String {
    let total = max(ms, 0) / 1000
    return String(format: "%d:%02d", total / 60, total % 60)
}

/// The companion lyrics panel: live, line-by-line synced lyrics, which a widget cannot do.
struct PanelView: View {
    @ObservedObject var model: PlaybackModel

    static let size = CGSize(width: 364, height: 440)
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        Group {
            if let track = model.nowPlaying {
                VStack(alignment: .leading, spacing: 10) {
                    header(track)
                    LyricsList(model: model, track: track)
                    progress(track)
                    controls(track)
                }
                .padding(18)
            } else {
                emptyState
            }
        }
        .frame(width: Self.size.width, height: Self.size.height)
        // A background never changes the layout size. As a ZStack sibling the oversized art image
        // widened the panel and pushed the content off the left edge.
        .background { backdrop }
        .clipped()
    }

    private var backdrop: some View {
        ZStack {
            if let art = model.art {
                Image(nsImage: art).resizable().scaledToFill()
                    .frame(width: Self.size.width, height: Self.size.height)
                    .scaleEffect(1.25).blur(radius: 40).saturation(1.5)
            } else {
                LinearGradient(colors: [.indigo, .purple], startPoint: .topLeading, endPoint: .bottomTrailing)
            }
            Rectangle().fill(.ultraThinMaterial)
        }
        .frame(width: Self.size.width, height: Self.size.height)
        .clipped()
    }

    private func header(_ track: NowPlaying) -> some View {
        HStack(spacing: 12) {
            artwork(size: 46, radius: 10)
            VStack(alignment: .leading, spacing: 1) {
                Text(track.title).font(.system(size: 14.5, weight: .semibold)).lineLimit(1)
                Text(track.artist).font(.system(size: 12)).foregroundStyle(.secondary).lineLimit(1)
            }
            Spacer(minLength: 0)
        }
    }

    @ViewBuilder
    private func artwork(size: CGFloat, radius: CGFloat) -> some View {
        if let art = model.art {
            Image(nsImage: art).resizable().scaledToFill().frame(width: size, height: size)
                .clipShape(RoundedRectangle(cornerRadius: radius, style: .continuous))
        } else {
            RoundedRectangle(cornerRadius: radius, style: .continuous).fill(.quaternary).frame(width: size, height: size)
        }
    }

    private func progress(_ track: NowPlaying) -> some View {
        TimelineView(.animation(minimumInterval: 0.5, paused: track.state != .playing)) { context in
            VStack(spacing: 4) {
                ProgressBar(fraction: track.fraction(at: context.date))
                HStack {
                    Text(clock(track.positionMs(at: context.date)))
                    Spacer()
                    Text("-" + clock(track.durationMs - track.positionMs(at: context.date)))
                }
                .font(.system(size: 10.5).monospacedDigit()).foregroundStyle(.secondary)
            }
        }
    }

    private func controls(_ track: NowPlaying) -> some View {
        HStack(spacing: 26) {
            Spacer()
            control("backward.fill", size: 20) { model.send("previous track") }
            Button { model.send("playpause") } label: {
                Image(systemName: track.state == .playing ? "pause.fill" : "play.fill")
                    .font(.system(size: 18)).frame(width: 42, height: 42)
                    .background(Circle().fill(Color.primary))
                    .foregroundStyle(scheme == .dark ? Color(white: 0.1) : Color.white)
            }
            .buttonStyle(.plain)
            control("forward.fill", size: 20) { model.send("next track") }
            Spacer()
        }
    }

    private func control(_ symbol: String, size: CGFloat, action: @escaping () -> Void) -> some View {
        Button(action: action) { Image(systemName: symbol).font(.system(size: size)) }.buttonStyle(.plain)
    }

    private var emptyState: some View {
        VStack(spacing: 8) {
            Image(systemName: model.accessDenied ? "lock.fill" : "music.note").font(.system(size: 30))
            Text(model.accessDenied ? "Allow Tideline to control Spotify" : "Nothing playing").font(.headline)
            Text(model.accessDenied
                 ? "System Settings > Privacy & Security > Automation > Tideline > Spotify"
                 : "Play something in Spotify.")
                .font(.caption).foregroundStyle(.secondary).multilineTextAlignment(.center)
        }
        .padding(30)
    }
}

private struct ProgressBar: View {
    let fraction: Double

    var body: some View {
        GeometryReader { proxy in
            ZStack(alignment: .leading) {
                Capsule().fill(Color.primary.opacity(0.18))
                Capsule().fill(Color.primary).frame(width: proxy.size.width * min(max(fraction, 0), 1))
            }
        }
        .frame(height: 4)
    }
}

private struct LyricsList: View {
    @ObservedObject var model: PlaybackModel
    let track: NowPlaying

    var body: some View {
        Group {
            if let lyrics = model.lyrics {
                if lyrics.instrumental {
                    message("Instrumental")
                } else if lyrics.lines.isEmpty {
                    message("No lyrics found")
                } else if lyrics.synced {
                    synced(lyrics.lines)
                } else {
                    plain(lyrics.lines)
                }
            } else {
                message("Looking for lyrics…")
            }
        }
        .frame(maxHeight: .infinity)
    }

    private func message(_ text: String) -> some View {
        Text(text).font(.system(size: 15, weight: .medium)).foregroundStyle(.secondary)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
    }

    private func plain(_ lines: [LyricLine]) -> some View {
        ScrollView(showsIndicators: false) {
            VStack(alignment: .leading, spacing: 8) {
                ForEach(lines.indices, id: \.self) { index in
                    Text(lines[index].text).font(.system(size: 16, weight: .semibold)).foregroundStyle(.secondary)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
    }

    private func synced(_ lines: [LyricLine]) -> some View {
        ScrollViewReader { proxy in
            TimelineView(.animation(minimumInterval: 0.2, paused: track.state != .playing)) { context in
                let current = LyricTimeline.currentIndex(in: lines, at: track.positionMs(at: context.date))
                ScrollView(showsIndicators: false) {
                    VStack(alignment: .leading, spacing: 12) {
                        ForEach(lines.indices, id: \.self) { index in
                            line(lines[index], isCurrent: index == current).id(index)
                        }
                    }
                    .padding(.vertical, 90)
                    .frame(maxWidth: .infinity, alignment: .leading)
                }
                .onChange(of: current) { _, new in
                    guard let new else { return }
                    withAnimation(.easeInOut(duration: 0.4)) { proxy.scrollTo(new, anchor: .center) }
                }
                .onAppear { if let current { proxy.scrollTo(current, anchor: .center) } }
            }
        }
        .mask(LinearGradient(stops: [
            .init(color: .clear, location: 0), .init(color: .black, location: 0.18),
            .init(color: .black, location: 0.82), .init(color: .clear, location: 1),
        ], startPoint: .top, endPoint: .bottom))
    }

    private func line(_ line: LyricLine, isCurrent: Bool) -> some View {
        Button { model.seek(toMs: line.startMs) } label: {
            Text(line.text.isEmpty ? "♪" : line.text)
                .font(.system(size: isCurrent ? 24 : 17, weight: isCurrent ? .bold : .semibold))
                .foregroundStyle(isCurrent ? Color.primary : Color.secondary)
                .multilineTextAlignment(.leading)
                .frame(maxWidth: .infinity, alignment: .leading)
                .animation(.easeInOut(duration: 0.25), value: isCurrent)
        }
        .buttonStyle(.plain)
    }
}
