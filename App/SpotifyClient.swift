import AppKit
import os
import TidelineCore

struct SpotifyReading: Equatable {
    var trackID: String
    var title: String
    var artist: String
    var album: String
    var durationMs: Int
    var positionMs: Int
    var state: PlaybackState
    var artworkURL: URL?
    /// Midpoint of the AppleScript call. Spotify sampled the position somewhere inside it, so this is a
    /// better anchor than the time the reply arrived.
    var sampledAt: Date
}

enum SpotifyError: Error {
    case notAuthorized
    case script(String)
}

/// Talks to the Spotify desktop app over AppleScript. All scripting runs on one serial queue
/// (NSAppleScript is not thread-safe) and nothing is sent unless Spotify is already running,
/// because a `tell` would otherwise launch it.
final class SpotifyClient {
    static let bundleID = "com.spotify.client"
    private let queue = DispatchQueue(label: "com.priyanshu.tideline.applescript")
    private let log = Logger(subsystem: "com.priyanshu.tideline", category: "spotify")
    private var compiledRead: NSAppleScript?

    var isRunning: Bool {
        !NSRunningApplication.runningApplications(withBundleIdentifier: Self.bundleID).isEmpty
    }

    /// Opens Spotify, or brings it to the front when it is already running. Never sends a command to it.
    static func openApp() {
        guard let url = NSWorkspace.shared.urlForApplication(withBundleIdentifier: bundleID) else { return }
        NSWorkspace.shared.openApplication(at: url, configuration: NSWorkspace.OpenConfiguration())
    }

    // Avoid short variable names: `st` is a reserved word in AppleScript and fails to compile.
    private static let readSource = """
    tell application "Spotify"
        set playerStatus to player state as string
        if playerStatus is "stopped" then return "stopped"
        set theTrack to current track
        set positionMs to round ((player position) * 1000)
        set artURL to ""
        try
            set artURL to artwork url of theTrack
        end try
        set headPart to playerStatus & tab & (id of theTrack) & tab & (name of theTrack) & tab & (artist of theTrack)
        return headPart & tab & (album of theTrack) & tab & (duration of theTrack) & tab & positionMs & tab & artURL
    end tell
    """

    /// Calls back on the main queue. `.success(nil)` means Spotify is closed or stopped.
    func read(completion: @escaping (Result<SpotifyReading?, SpotifyError>) -> Void) {
        guard isRunning else { return completion(.success(nil)) }
        queue.async {
            let result = self.readSync()
            DispatchQueue.main.async { completion(result) }
        }
    }

    func command(_ verb: String) {
        guard isRunning else { return }
        queue.async { _ = self.run("tell application \"Spotify\" to \(verb)") }
    }

    func seek(toMs ms: Int) {
        command("set player position to \(Double(ms) / 1000.0)")
    }

    private func readSync() -> Result<SpotifyReading?, SpotifyError> {
        let started = Date()
        let script = compiledRead ?? NSAppleScript(source: Self.readSource)
        compiledRead = script
        let result = run(script)
        let sampledAt = Date(timeIntervalSince1970: (started.timeIntervalSince1970 + Date().timeIntervalSince1970) / 2)
        switch result {
        case .failure(let error): return .failure(error)
        case .success(let text):
            if text == "stopped" { return .success(nil) }
            let parts = text.components(separatedBy: "\t")
            guard parts.count == 8, let duration = Int(parts[5]), let position = Int(parts[6]) else {
                log.error("SpotifyClient.readSync: unexpected reply \(text, privacy: .private)")
                return .failure(.script("unexpected reply"))
            }
            let state = PlaybackState(rawValue: parts[0]) ?? .paused
            return .success(SpotifyReading(trackID: parts[1], title: parts[2], artist: parts[3], album: parts[4],
                                           durationMs: duration, positionMs: position, state: state,
                                           artworkURL: URL(string: parts[7]), sampledAt: sampledAt))
        }
    }

    private func run(_ source: String) -> Result<String, SpotifyError> {
        run(NSAppleScript(source: source))
    }

    private func run(_ script: NSAppleScript?) -> Result<String, SpotifyError> {
        var errorInfo: NSDictionary?
        let descriptor = script?.executeAndReturnError(&errorInfo)
        if let errorInfo {
            let code = errorInfo[NSAppleScript.errorNumber] as? Int ?? 0
            log.error("SpotifyClient.run: AppleScript error code=\(code)")
            return .failure(code == -1743 ? .notAuthorized : .script("AppleScript error \(code)"))
        }
        return .success(descriptor?.stringValue ?? "")
    }
}
