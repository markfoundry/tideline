import AppKit
import os
import TidelineCore
import WidgetKit

/// Owns the current track. Listens to Spotify, publishes `now.json` + `lyrics.json` for the widget,
/// and drives the lyrics panel. Everything here runs on the main queue.
final class PlaybackModel: ObservableObject {
    @Published private(set) var nowPlaying: NowPlaying?
    @Published private(set) var lyrics: LyricsFile?
    /// The lookup for the current track got no answer (offline, timeout, server error). It is tried again while playing.
    @Published private(set) var lyricsFailed = false
    @Published private(set) var art: NSImage?
    @Published private(set) var accessDenied = false
    @Published private(set) var lyricsEnabled = Store.readSettings().lyricsEnabled

    /// How long a new track waits for its art and lyrics before the widget is updated anyway.
    private static let holdTimeout: TimeInterval = 1.2

    private let client = SpotifyClient()
    private let lyricsService = LyricsService()
    private let log = Logger(subsystem: "com.priyanshu.tideline", category: "model")
    private var pollTimer: Timer?
    private var commandObserver: DarwinCommandObserver?
    private var lyricsTask: Task<Void, Never>?
    private var lyricsLoading = false
    private var lyricsRetry = LyricsRetrySchedule()
    private var artTask: Task<Void, Never>?
    private var refreshWork: DispatchWorkItem?
    private var settleWork: [DispatchWorkItem] = []
    private var lastPublish = Date.distantPast

    /// A new track is published once, when its art and lyrics are in, so the widget renders one clean
    /// change instead of three (info, then art, then lyrics).
    private var holding = false
    private var holdToken = 0
    private var awaitingArt = false
    private var awaitingLyrics = false

    init() {}

    /// For the preview tool: a model with fixed state that never talks to Spotify.
    init(preview nowPlaying: NowPlaying?, lyrics: LyricsFile?, art: NSImage?, accessDenied: Bool = false) {
        self.nowPlaying = nowPlaying
        self.lyrics = lyrics
        self.art = art
        self.accessDenied = accessDenied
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
        // On a reinstall the new copy may already be running: wiping the shared files then erases ITS state.
        let me = ProcessInfo.processInfo.processIdentifier
        let others = NSRunningApplication.runningApplications(withBundleIdentifier: Bundle.main.bundleIdentifier ?? "")
            .filter { $0.processIdentifier != me }
        if others.isEmpty { removeSharedFiles() }
        reloadWidgets()
    }

    @objc private func spotifyChanged(_ note: Notification) {
        let keys = (note.userInfo?.keys.map { "\($0)" } ?? []).sorted().joined(separator: ",")
        log.info("PlaybackModel.spotifyChanged: keys=\(keys, privacy: .public)")
        requestRefresh()
    }

    @objc private func appLaunchedOrQuit(_ note: Notification) {
        let app = note.userInfo?[NSWorkspace.applicationUserInfoKey] as? NSRunningApplication
        if app?.bundleIdentifier == SpotifyClient.bundleID { requestRefresh() }
    }

    // MARK: commands

    func handle(_ command: DarwinCommand) {
        log.info("PlaybackModel.handle: \(command.rawValue, privacy: .public)")
        switch command {
        case .playPause: togglePlayPause()
        case .next: skip("next track")
        case .previous: skip("previous track")
        case .lyrics: applyLyricsSetting()
        case .ping: break
        }
    }

    /// Flips the state here and in the widget first, then asks Spotify. The buttons feel instant and
    /// the settle reads below correct anything Spotify disagrees with.
    func togglePlayPause() {
        if !holding, let current = nowPlaying, current.state != .stopped {
            let flipped = current.togglingPlayback(at: Date())
            nowPlaying = flipped
            updatePolling(for: flipped.state)
            publish()
        }
        client.command("playpause")
        scheduleSettleReads()
    }

    func skip(_ verb: String) {
        client.command(verb)
        scheduleSettleReads()
    }

    /// The panel's switch. The widget's button writes the same file and posts a command instead.
    func setLyricsEnabled(_ value: Bool) {
        Store.writeSettings(TidelineSettings(lyricsEnabled: value))
        applyLyricsSetting()
    }

    /// Reads the switch from settings.json and starts or stops fetching lyrics to match.
    private func applyLyricsSetting() {
        let enabled = Store.readSettings().lyricsEnabled
        guard enabled != lyricsEnabled else { return reloadWidgets() }
        lyricsEnabled = enabled
        log.info("PlaybackModel.applyLyricsSetting: lyricsEnabled=\(enabled)")
        if enabled {
            if holding { awaitingLyrics = true }
            if let track = nowPlaying { loadLyrics(for: track) }
        } else {
            lyricsTask?.cancel()
            lyricsLoading = false
            lyrics = nil
            lyricsFailed = false
            lyricsRetry.reset()
            awaitingLyrics = false
            try? FileManager.default.removeItem(at: TidelinePaths.lyricsFile)
            if holding { publishWhenReady() }
        }
        reloadWidgets()
    }

    func seek(toMs ms: Int) {
        client.seek(toMs: ms)
        scheduleSettleReads()
    }

    // MARK: reading Spotify

    func refresh() {
        client.read { [weak self] result in self?.apply(result) }
    }

    /// Coalesces bursts: Spotify often posts two events for one change.
    private func requestRefresh(after delay: TimeInterval = 0.08) {
        refreshWork?.cancel()
        let work = DispatchWorkItem { [weak self] in self?.refresh() }
        refreshWork = work
        DispatchQueue.main.asyncAfter(deadline: .now() + delay, execute: work)
    }

    /// Spotify's reported position keeps settling for a moment after a change, so read it again a few times.
    private func scheduleSettleReads() {
        settleWork.forEach { $0.cancel() }
        settleWork = [0.5, 1.5, 3.0].map { delay in
            let work = DispatchWorkItem { [weak self] in self?.refresh() }
            DispatchQueue.main.asyncAfter(deadline: .now() + delay, execute: work)
            return work
        }
    }

    private func apply(_ result: Result<SpotifyReading?, SpotifyError>) {
        switch result {
        case .failure(.notAuthorized):
            accessDenied = true
        case .failure(.script(let message)):
            // Not a permission problem: keep what is showing, but say so in the log instead of hiding it.
            log.error("PlaybackModel.apply: could not read Spotify: \(message, privacy: .public)")
        case .success(nil):
            accessDenied = false
            clearTrack()
        case .success(let reading?):
            accessDenied = false
            update(with: reading)
        }
    }

    private func update(with reading: SpotifyReading) {
        let previous = nowPlaying
        let sameTrack = previous?.trackID == reading.trackID
        var next = NowPlaying(trackID: reading.trackID, title: reading.title, artist: reading.artist, album: reading.album,
                              durationMs: reading.durationMs, positionMs: reading.positionMs, positionAt: reading.sampledAt,
                              state: reading.state, artFile: sameTrack ? previous?.artFile : nil)
        if let url = reading.artworkURL, !sameTrack, ArtService.exists(ArtService.fileName(for: url)) {
            next.artFile = ArtService.fileName(for: url)
        }

        let predicted = previous?.positionMs(at: reading.sampledAt) ?? 0
        let drift = sameTrack ? abs(reading.positionMs - predicted) : 0
        let stateChanged = previous?.state != next.state
        log.info("PlaybackModel.update: sameTrack=\(sameTrack) state=\(next.state.rawValue, privacy: .public) drift=\(drift)ms")
        nowPlaying = next
        updatePolling(for: next.state)

        if !sameTrack {
            beginTrack(next, artworkURL: reading.artworkURL)
        } else if holding {
            return
        } else if stateChanged {
            publish()
            scheduleSettleReads()
        } else if drift > 600, Date().timeIntervalSince(lastPublish) > 1 {
            publish()
        }
        retryLyricsIfDue(for: next)
        restoreSharedFilesIfMissing()
    }

    private func beginTrack(_ track: NowPlaying, artworkURL: URL?) {
        lyrics = nil
        lyricsFailed = false
        lyricsLoading = false
        lyricsRetry.reset()
        art = track.artFile.flatMap { NSImage(contentsOf: TidelinePaths.artFile(named: $0)) }
        awaitingLyrics = lyricsEnabled
        awaitingArt = artworkURL != nil && track.artFile == nil
        holding = true
        holdToken += 1
        let token = holdToken
        if lyricsEnabled { loadLyrics(for: track) }
        if awaitingArt { loadArt(from: artworkURL) }
        DispatchQueue.main.asyncAfter(deadline: .now() + Self.holdTimeout) { [weak self] in self?.endHold(token) }
        scheduleSettleReads()
    }

    private func endHold(_ token: Int) {
        guard holding, token == holdToken else { return }
        holding = false
        publish()
    }

    private func publishWhenReady() {
        guard holding else { return publish() }
        if !awaitingArt && !awaitingLyrics {
            holding = false
            publish()
        }
    }

    private func clearTrack() {
        guard nowPlaying != nil else { return }
        nowPlaying = nil
        lyrics = nil
        lyricsFailed = false
        lyricsRetry.reset()
        art = nil
        holding = false
        updatePolling(for: .stopped)
        removeSharedFiles()
        reloadWidgets()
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
            let name = await ArtService.fetch(url)
            await self?.finishArt(name, trackID: trackID)
        }
    }

    @MainActor
    private func finishArt(_ name: String?, trackID: String?) {
        guard !Task.isCancelled, nowPlaying?.trackID == trackID else { return }
        awaitingArt = false
        if let name {
            nowPlaying?.artFile = name
            art = NSImage(contentsOf: TidelinePaths.artFile(named: name))
        }
        publishWhenReady()
    }

}

extension PlaybackModel {
    // MARK: lyrics

    private func loadLyrics(for track: NowPlaying) {
        lyricsTask?.cancel()
        lyricsLoading = true
        lyricsTask = Task { [weak self, lyricsService] in
            let result = await lyricsService.lyrics(for: track)
            await self?.finishLyrics(result, trackID: track.trackID)
        }
    }

    @MainActor
    private func finishLyrics(_ result: LyricsResult, trackID: String) {
        guard !Task.isCancelled, lyricsEnabled, nowPlaying?.trackID == trackID else { return }
        lyricsLoading = false
        awaitingLyrics = false
        switch result {
        case .found(let file):
            lyricsFailed = false
            lyricsRetry.reset()
            lyrics = file
            try? Store.write(file, to: TidelinePaths.lyricsFile)
            publishWhenReady()
        case .failed:
            // Not "no lyrics": nothing is written for the widget, the panel says it could not load, and the
            // next poll after the wait asks again. Only the first failure needs a redraw.
            let alreadyFailed = lyricsFailed
            lyricsFailed = true
            lyricsRetry.recordFailure(at: Date())
            log.notice("PlaybackModel.finishLyrics: lookup failed, failures=\(self.lyricsRetry.failures)")
            if holding || !alreadyFailed { publishWhenReady() }
        }
    }

    /// Called on every read of Spotify (the 5 s poll while playing, and every Spotify event). Asks for lyrics again
    /// once the wait after a failed lookup is over, so a track that started offline gets its lyrics when the
    /// connection is back.
    private func retryLyricsIfDue(for track: NowPlaying) {
        guard lyricsEnabled, lyricsFailed, !lyricsLoading, !holding, lyricsRetry.isDue(at: Date()) else { return }
        loadLyrics(for: track)
    }
}

extension PlaybackModel {
    // MARK: widget

    private func publish() {
        guard let nowPlaying else { return }
        do {
            try Store.write(nowPlaying, to: TidelinePaths.nowFile)
        } catch {
            log.error("PlaybackModel.publish: write failed \(error.localizedDescription, privacy: .public)")
        }
        lastPublish = Date()
        reloadWidgets()
    }

    /// The app has more than one widget, so reload them all.
    private func reloadWidgets() {
        WidgetCenter.shared.reloadAllTimelines()
    }

    private func removeSharedFiles() {
        try? FileManager.default.removeItem(at: TidelinePaths.nowFile)
        try? FileManager.default.removeItem(at: TidelinePaths.lyricsFile)
    }

    /// The widgets read two files and the host only writes them when something changes. If they vanish while the same
    /// song keeps playing (a copy of the app shutting down, a cleanup), nothing would write them again until the track
    /// changes, and every widget would say "Nothing playing". Every read checks and puts them back.
    private func restoreSharedFilesIfMissing() {
        guard !holding, nowPlaying != nil else { return }
        let fileManager = FileManager.default
        var published = false
        if !fileManager.fileExists(atPath: TidelinePaths.nowFile.path) {
            log.notice("PlaybackModel.restoreSharedFilesIfMissing: now.json was missing, writing it again")
            publish()
            published = true
        }
        if lyricsEnabled, let lyrics, !fileManager.fileExists(atPath: TidelinePaths.lyricsFile.path) {
            try? Store.write(lyrics, to: TidelinePaths.lyricsFile)
            if !published { reloadWidgets() }
        }
    }
}
