import Foundation

/// Where the host app and the widget exchange files.
///
/// The widget is sandboxed and the build is ad-hoc signed (no team ID), so App Groups are not
/// usable. The host (not sandboxed) writes here and the widget reaches it through a sandbox
/// read-write exception for this one folder: it reads the files, and its buttons write `now.json`
/// and `settings.json`. Moving to a team-prefixed App Group later only changes `dataDir`.
public enum TidelinePaths {
    /// The real home directory. `NSHomeDirectory()` returns the container inside the sandbox.
    public static var realHome: URL {
        if let pw = getpwuid(getuid()), let dir = pw.pointee.pw_dir {
            return URL(fileURLWithPath: String(cString: dir), isDirectory: true)
        }
        return URL(fileURLWithPath: NSHomeDirectory(), isDirectory: true)
    }

    public static var dataDir: URL {
        realHome.appendingPathComponent("Library/Application Support/Tideline", isDirectory: true)
    }

    public static var nowFile: URL { dataDir.appendingPathComponent("now.json") }
    public static var lyricsFile: URL { dataDir.appendingPathComponent("lyrics.json") }
    public static var settingsFile: URL { dataDir.appendingPathComponent("settings.json") }
    public static func artFile(named name: String) -> URL { dataDir.appendingPathComponent(name) }
}
