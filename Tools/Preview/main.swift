import AppKit
import SwiftUI
import TidelineCore
import TidelineUI
import WidgetKit

// Usage: TidelinePreview <output dir>
// Renders the widget views (sample data, generated art) for every size, in light and dark, playing and paused.

_ = NSApplication.shared

func makeArt() -> NSImage {
    NSImage(size: NSSize(width: 256, height: 256), flipped: false) { rect in
        NSGradient(colors: [NSColor(red: 1, green: 0.49, blue: 0.37, alpha: 1), NSColor(red: 0.84, green: 0.25, blue: 0.56, alpha: 1),
                            NSColor(red: 0.24, green: 0.16, blue: 0.53, alpha: 1)])?.draw(in: rect, angle: -70)
        NSColor(red: 1, green: 0.85, blue: 0.54, alpha: 1).setFill()
        NSBezierPath(ovalIn: NSRect(x: 150, y: 150, width: 56, height: 56)).fill()
        NSColor(red: 0.12, green: 0.08, blue: 0.3, alpha: 1).setFill()
        NSBezierPath(ovalIn: NSRect(x: -60, y: -150, width: 380, height: 230)).fill()
        return true
    }
}

func entry(state: PlaybackState, withLyrics: Bool, withArt: Bool) -> TrackEntry {
    let now = Date()
    let track = NowPlaying(trackID: "sample", title: "Slow Tide Signal", artist: "Halcyon Static", album: "Low Orbit Summer",
                           durationMs: 228_000, positionMs: 102_000, positionAt: now, state: state)
    let window = withLyrics
        ? LyricWindow(previous: "I keep the radio turned down low", current: "So only the two of us know",
                      next: ["Every wave that left the shore", "Comes back softer than before", "We count the boats along the bay"])
        : .empty
    return TrackEntry(date: now, track: track, art: withArt ? makeArt() : nil, lyrics: window, hasSyncedLyrics: withLyrics)
}

let sizes: [(String, WidgetFamily, CGSize)] = [
    ("small", .systemSmall, CGSize(width: 170, height: 170)),
    ("medium", .systemMedium, CGSize(width: 364, height: 170)),
    ("large", .systemLarge, CGSize(width: 364, height: 382)),
]

func render(_ entry: TrackEntry, family: WidgetFamily, size: CGSize, scheme: ColorScheme, to url: URL) {
    let view = EntryContent(entry: entry, family: family, mode: .fullColor, scheme: scheme)
        .frame(width: size.width, height: size.height)
        .background { Backdrop(entry: entry, family: family, mode: .fullColor) }
        .clipShape(RoundedRectangle(cornerRadius: 24, style: .continuous))
        .padding(20)
        .background(scheme == .dark ? Color(red: 0.16, green: 0.12, blue: 0.3) : Color(red: 0.85, green: 0.89, blue: 1))
        .environment(\.colorScheme, scheme)
    let host = NSHostingView(rootView: view)
    host.frame = NSRect(x: 0, y: 0, width: size.width + 40, height: size.height + 40)
    host.layoutSubtreeIfNeeded()
    RunLoop.main.run(until: Date().addingTimeInterval(0.3))
    guard let rep = host.bitmapImageRepForCachingDisplay(in: host.bounds) else { return }
    rep.size = host.bounds.size
    host.cacheDisplay(in: host.bounds, to: rep)
    try? rep.representation(using: .png, properties: [:])?.write(to: url)
}

let out = URL(fileURLWithPath: CommandLine.arguments.dropFirst().first ?? "preview-out", isDirectory: true)
try? FileManager.default.createDirectory(at: out, withIntermediateDirectories: true)
for (name, family, size) in sizes {
    for scheme in [ColorScheme.dark, .light] {
        let tag = scheme == .dark ? "dark" : "light"
        render(entry(state: .paused, withLyrics: true, withArt: true), family: family, size: size, scheme: scheme,
               to: out.appendingPathComponent("\(name)-\(tag)-paused.png"))
    }
    render(entry(state: .paused, withLyrics: false, withArt: false), family: family, size: size, scheme: .dark,
           to: out.appendingPathComponent("\(name)-dark-nolyrics-noart.png"))
    render(entry(state: .playing, withLyrics: false, withArt: true), family: family, size: size, scheme: .dark,
           to: out.appendingPathComponent("\(name)-dark-nolyrics-art.png"))
}
render(.nothing(at: Date()), family: .systemMedium, size: CGSize(width: 364, height: 170), scheme: .dark,
       to: out.appendingPathComponent("empty-dark.png"))

// The lyrics panel (the popover), mid-song.
let panelLines = ["Streetlights hum a borrowed tune", "Your window glows a quiet blue", "I keep the radio turned down low",
                  "So only the two of us know", "Every wave that left the shore", "Comes back softer than before",
                  "We count the boats along the bay", "Pretend the night won't fade away", "Hold the signal, hold it slow"]
let panelLyrics = LyricsFile(trackID: "sample", synced: true,
                             lines: panelLines.enumerated().map { LyricLine(startMs: $0.offset * 5000, text: $0.element) })
let panelTrack = NowPlaying(trackID: "sample", title: "Slow Tide Signal", artist: "Halcyon Static", album: "Low Orbit Summer",
                            durationMs: 228_000, positionMs: 17_000, positionAt: Date(), state: .paused)
for scheme in [ColorScheme.dark, .light] {
    let model = PlaybackModel(preview: panelTrack, lyrics: panelLyrics, art: makeArt())
    let view = PanelView(model: model).environment(\.colorScheme, scheme)
    let host = NSHostingView(rootView: view)
    host.frame = NSRect(origin: .zero, size: PanelView.size)
    host.layoutSubtreeIfNeeded()
    RunLoop.main.run(until: Date().addingTimeInterval(0.6))
    host.layoutSubtreeIfNeeded()
    if let rep = host.bitmapImageRepForCachingDisplay(in: host.bounds) {
        rep.size = host.bounds.size
        host.cacheDisplay(in: host.bounds, to: rep)
        try? rep.representation(using: .png, properties: [:])?.write(to: out.appendingPathComponent("panel-\(scheme == .dark ? "dark" : "light").png"))
    }
}
let noLyrics = PlaybackModel(preview: panelTrack, lyrics: .none(trackID: "sample"), art: makeArt())
let noLyricsHost = NSHostingView(rootView: PanelView(model: noLyrics).environment(\.colorScheme, .dark))
noLyricsHost.frame = NSRect(origin: .zero, size: PanelView.size)
noLyricsHost.layoutSubtreeIfNeeded()
if let rep = noLyricsHost.bitmapImageRepForCachingDisplay(in: noLyricsHost.bounds) {
    rep.size = noLyricsHost.bounds.size
    noLyricsHost.cacheDisplay(in: noLyricsHost.bounds, to: rep)
    try? rep.representation(using: .png, properties: [:])?.write(to: out.appendingPathComponent("panel-dark-nolyrics.png"))
}
print("Wrote previews to \(out.path)")
