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

func entry(state: PlaybackState, withLyrics: Bool, withArt: Bool, lyricsEnabled: Bool = true) -> TrackEntry {
    let now = Date()
    let track = NowPlaying(trackID: "sample", title: "Slow Tide Signal", artist: "Halcyon Static", album: "Low Orbit Summer",
                           durationMs: 228_000, positionMs: 102_000, positionAt: now, state: state)
    let window = withLyrics
        ? LyricWindow(previous: "I keep the radio turned down low", current: "So only the two of us know",
                      next: ["Every wave that left the shore", "Comes back softer than before", "We count the boats along the bay"])
        : .empty
    return TrackEntry(date: now, track: track, art: withArt ? makeArt() : nil, lyrics: window, hasSyncedLyrics: withLyrics,
                      lyricsEnabled: lyricsEnabled)
}

let sizes: [(String, WidgetFamily, CGSize)] = [
    ("small", .systemSmall, CGSize(width: 170, height: 170)),
    ("medium", .systemMedium, CGSize(width: 364, height: 170)),
    ("large", .systemLarge, CGSize(width: 364, height: 382)),
]

/// Renders with ImageRenderer rather than NSHostingView.cacheDisplay, because only ImageRenderer draws the blur.
func renderPNG<V: View>(_ view: V, size: CGSize, to url: URL) {
    // This tool runs on the main thread, so the main actor requirement of ImageRenderer holds.
    MainActor.assumeIsolated {
        let renderer = ImageRenderer(content: view.frame(width: size.width, height: size.height))
        renderer.scale = 2
        guard let image = renderer.nsImage, let tiff = image.tiffRepresentation,
              let rep = NSBitmapImageRep(data: tiff) else { return }
        try? rep.representation(using: .png, properties: [:])?.write(to: url)
    }
}

func render(_ entry: TrackEntry, family: WidgetFamily, size: CGSize, scheme: ColorScheme, to url: URL) {
    let view = EntryContent(entry: entry, family: family, mode: .fullColor, scheme: scheme)
        .frame(width: size.width, height: size.height)
        .background { Backdrop(entry: entry, family: family, mode: .fullColor) }
        .clipShape(RoundedRectangle(cornerRadius: 24, style: .continuous))
        .padding(20)
        .background(scheme == .dark ? Color(red: 0.16, green: 0.12, blue: 0.3) : Color(red: 0.85, green: 0.89, blue: 1))
        .environment(\.colorScheme, scheme)
    renderPNG(view, size: CGSize(width: size.width + 40, height: size.height + 40), to: url)
}

func renderMini(_ entry: TrackEntry, scheme: ColorScheme, to url: URL) {
    let size = CGSize(width: 170, height: 170)
    let view = MiniContent(entry: entry, mode: .fullColor, scheme: scheme)
        .frame(width: size.width, height: size.height)
        .background { MiniBackdrop(entry: entry, mode: .fullColor) }
        .clipShape(RoundedRectangle(cornerRadius: 24, style: .continuous))
        .padding(20)
        .background(scheme == .dark ? Color(red: 0.16, green: 0.12, blue: 0.3) : Color(red: 0.85, green: 0.89, blue: 1))
        .environment(\.colorScheme, scheme)
    renderPNG(view, size: CGSize(width: size.width + 40, height: size.height + 40), to: url)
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
    render(entry(state: .paused, withLyrics: false, withArt: true, lyricsEnabled: false), family: family, size: size, scheme: .dark,
           to: out.appendingPathComponent("\(name)-dark-lyricsoff.png"))
}
renderMini(entry(state: .paused, withLyrics: false, withArt: true), scheme: .dark, to: out.appendingPathComponent("mini-dark-paused.png"))
renderMini(entry(state: .playing, withLyrics: false, withArt: false), scheme: .dark, to: out.appendingPathComponent("mini-dark-noart.png"))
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
    renderPNG(view, size: PanelView.size, to: out.appendingPathComponent("panel-\(scheme == .dark ? "dark" : "light").png"))
}
let noLyrics = PlaybackModel(preview: panelTrack, lyrics: .none(trackID: "sample"), art: makeArt())
renderPNG(PanelView(model: noLyrics).environment(\.colorScheme, .dark), size: PanelView.size,
          to: out.appendingPathComponent("panel-dark-nolyrics.png"))

// The settings window as the app builds it (never shown), so the Form draws as it does on screen.
func renderSettings(updates: UpdateModel, model: PlaybackModel, scheme: ColorScheme, to url: URL) {
    MainActor.assumeIsolated {
        // Built the way AppDelegate.showSettings builds the real window.
        let controller = NSHostingController(rootView: SettingsView(updates: updates, model: model) {}
            // A window that is not on screen counts as inactive, which would grey out the prominent button.
            .environment(\.controlActiveState, .key))
        let window = NSWindow(contentViewController: controller)
        window.title = "Tideline"
        window.styleMask = [.titled, .closable]
        window.appearance = NSAppearance(named: scheme == .dark ? .darkAqua : .aqua)
        window.setContentSize(controller.view.fittingSize)
        window.contentView?.layoutSubtreeIfNeeded()
        // The frame view includes the title bar.
        guard let frame = window.contentView?.superview,
              let rep = frame.bitmapImageRepForCachingDisplay(in: frame.bounds) else { return }
        frame.cacheDisplay(in: frame.bounds, to: rep)
        try? rep.representation(using: .png, properties: [:])?.write(to: url)
    }
}

let release = URL(string: "https://example.com/releases/v0.2.0")!
let settingsStates: [(String, UpdateStatus?, Bool, Bool, NowPlaying?)] = [
    // name, update status, checking, Spotify access denied, current track
    ("default", nil, false, false, panelTrack),
    ("update", .available(version: "0.2.0", notesURL: release, downloadURL: release), false, false, panelTrack),
    ("checking", nil, true, false, panelTrack),
    ("uptodate", .upToDate, false, false, panelTrack),
    ("unknown", .unknown, false, false, panelTrack),
    ("waiting", nil, false, false, nil),
    ("accessoff", nil, false, true, nil),
]
for (name, status, checking, denied, track) in settingsStates {
    for scheme in [ColorScheme.light, .dark] {
        renderSettings(updates: UpdateModel(preview: status, isChecking: checking),
                       model: PlaybackModel(preview: track, lyrics: nil, art: nil, accessDenied: denied), scheme: scheme,
                       to: out.appendingPathComponent("settings-\(name)-\(scheme == .dark ? "dark" : "light").png"))
    }
}
print("Wrote previews to \(out.path)")
