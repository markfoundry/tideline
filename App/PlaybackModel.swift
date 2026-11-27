import AppKit
import os
import TidelineCore
import WidgetKit

/// Owns the current track. Listens to Spotify, publishes `now.json` + `lyrics.json` for the widget,
/// and drives the lyrics panel. Everything here runs on the main queue.
final class PlaybackModel: ObservableObject {
    @Published private(set) var nowPlaying: NowPlaying?
    @Published private(set) var lyrics: LyricsFile?
    @Published private(set) var art: NSImage?
    @Published private(set) var accessDenied = false

    static let widgetKind = "TidelineNowPlaying"
    private let client = SpotifyClient()
    private let lyricsService = LyricsService()
    private let log = Logger(subsystem: "com.priyanshu.tideline", category: "model")
    private var pollTimer: Timer?
    private var commandObserver: DarwinCommandObserver?
    private var lyricsTask: Task<Void, Never>?
    private var artTask: Task<Void, Never>?

    init() {}

    /// For the preview tool: a model with fixed state that never talks to Spotify.
    init(preview nowPlaying: NowPlaying, lyrics: LyricsFile?, art: NSImage?) {
        self.nowPlaying = nowPlaying
        self.lyrics = lyrics
        self.art = art
    }

    // MARK: lifecycle

    func start() {
        DistributedNotificationCenter.default().addObserver(
            self, selector: #selector(spotifyChanged), name: Notification.Name("com.spotify.client.PlaybackStateChanged"),
            object: nil, suspensionBehavior: .deliverImmediately)
        let workspace = NSWorkspace.shared.notificationCenter
        for name in [NSWorkspace.didLaunchApplicationNotification, NSWorkspace.didTerminateApplicationNotification] {
            workspace.addObserver(self, selector: #selector(appLaunchedOrQuit(_:)), name: name, object: nil)
        }
        commandObserver = DarwinCommandObserver { [weak self] command in self?.handle(command) }
        refresh()
    }

    func stop() {
        removeSharedFiles()
        WidgetCenter.shared.reloadTimelines(ofKind: Self.widgetKind)
    }

    @objc private func spotifyChanged(_ note: Notification) {
        log.info("PlaybackModel.spotifyChanged: event")
        refresh()
    }

    @objc private func appLaunchedOrQuit(_ note: Notification) {
        let app = note.userInfo?[NSWorkspace.applicationUserInfoKey] as? NSRunningApplication
        if app?.bundleIdentifier == SpotifyClient.bundleID { refresh() }
    }

    // MARK: commands

    func handle(_ command: DarwinCommand) {
        log.info("PlaybackModel.handle: \(command.rawValue, privacy: .public)")
        switch command {
        case .playPause: send("playpause")
        case .next: send("next track")
        case .previous: send("previous track")
        case .ping: break
        }
    }

    func send(_ verb: String) {
        client.command(verb)
        // Spotify posts its own change event; this is a safety net in case it is late.
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.4) { [weak self] in self?.refresh() }
    }

    func seek(toMs ms: Int) {
        client.seek(toMs: ms)
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.4) { [weak self] in self?.refresh() }
    }

    // MARK: reading Spotify

    func refresh() {
        client.read { [weak self] result in self?.apply(result) }
    }

    private func apply(_ result: Result<SpotifyReading?, SpotifyError>) {
        switch result {
        case .failure(.notAuthorized):
            accessDenied = true
        case .failure:
            break
        case .success(nil):
            accessDenied = false
            clearTrack()
        case .success(let reading?):
            accessDenied = false
            update(with: reading)
        }
    }

    private func update(with reading: SpotifyReading) {
        let now = Date()
        let previous = nowPlaying
        let sameTrack = previous?.trackID == reading.trackID
        var next = NowPlaying(trackID: reading.trackID, title: reading.title, artist: reading.artist, album: reading.album,
                              durationMs: reading.durationMs, positionMs: reading.positionMs, positionAt: now,
                              state: reading.state, artFile: sameTrack ? previous?.artFile : nil)
        if let url = reading.artworkURL, !sameTrack, ArtService.exists(ArtService.fileName(for: url)) {
            next.artFile = ArtService.fileName(for: url)
        }

        let drift = sameTrack ? abs(reading.positionMs - (previous?.positionMs(at: now) ?? 0)) : 0
        let material = !sameTrack || previous?.state != next.state || drift > 1500
        nowPlaying = next
        updatePolling(for: next.state)
        guard material else { return }

        if !sameTrack {
            lyrics = nil
            art = next.artFile.flatMap { NSImage(contentsOf: TidelinePaths.artFile(named: $0)) }
            loadLyrics(for: next)
            loadArt(from: reading.artworkURL)
        }
        publish()
    }

    private func clearTrack() {
        guard nowPlaying != nil else { return }
        nowPlaying = nil
        lyrics = nil
        art = nil
        updatePolling(for: .stopped)
        removeSharedFiles()
        WidgetCenter.shared.reloadTimelines(ofKind: Self.widgetKind)
    }

    private func updatePolling(for state: PlaybackState) {
        if state == .playing, pollTimer == nil {
            pollTimer = Timer.scheduledTimer(withTimeInterval: 5, repeats: true) { [weak self] _ in self?.refresh() }
        } else if state != .playing {
            pollTimer?.invalidate()
            pollTimer = nil
        }
    }

    // MARK: art and lyrics

    private func loadArt(from url: URL?) {
        artTask?.cancel()
        guard let url else { return }
        let trackID = nowPlaying?.trackID
        artTask = Task { [weak self] in
            guard let name = await ArtService.fetch(url) else { return }
            await self?.finishArt(name, trackID: trackID)
        }
    }

    @MainActor
    private func finishArt(_ name: String, trackID: String?) {
        guard !Task.isCancelled, nowPlaying?.trackID == trackID else { return }
        nowPlaying?.artFile = name
        art = NSImage(contentsOf: TidelinePaths.artFile(named: name))
        publish()
    }

    private func loadLyrics(for track: NowPlaying) {
        lyricsTask?.cancel()
        lyricsTask = Task { [weak self, lyricsService] in
            let file = await lyricsService.lyrics(for: track)
            await self?.finishLyrics(file, trackID: track.trackID)
        }
    }

    @MainActor
    private func finishLyrics(_ file: LyricsFile, trackID: String) {
        guard !Task.isCancelled, nowPlaying?.trackID == trackID else { return }
        lyrics = file
        try? Store.write(file, to: TidelinePaths.lyricsFile)
        publish()
    }

    // MARK: widget

    private func publish() {
        guard let nowPlaying else { return }
        do {
            try Store.write(nowPlaying, to: TidelinePaths.nowFile)
        } catch {
            log.error("PlaybackModel.publish: write failed \(error.localizedDescription, privacy: .public)")
        }
        WidgetCenter.shared.reloadTimelines(ofKind: Self.widgetKind)
    }

    private func removeSharedFiles() {
        try? FileManager.default.removeItem(at: TidelinePaths.nowFile)
        try? FileManager.default.removeItem(at: TidelinePaths.lyricsFile)
    }
}
