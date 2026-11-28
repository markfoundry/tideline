import CoreFoundation
import Foundation

/// Widget buttons cannot script Spotify (sandbox), so they post a Darwin notification and the
/// host app does the work.
public enum DarwinCommand: String, CaseIterable {
    case playPause = "com.priyanshu.tideline.cmd.playpause"
    case next = "com.priyanshu.tideline.cmd.next"
    case previous = "com.priyanshu.tideline.cmd.previous"
    case lyrics = "com.priyanshu.tideline.cmd.lyrics"
    case ping = "com.priyanshu.tideline.cmd.ping"

    public func post() {
        CFNotificationCenterPostNotification(
            CFNotificationCenterGetDarwinNotifyCenter(),
            CFNotificationName(rawValue as CFString),
            nil, nil, true
        )
    }
}

/// Host side. Delivers commands on the main run loop. Keep it alive while listening.
public final class DarwinCommandObserver {
    private let handler: (DarwinCommand) -> Void

    public init(handler: @escaping (DarwinCommand) -> Void) {
        self.handler = handler
        let center = CFNotificationCenterGetDarwinNotifyCenter()
        let me = Unmanaged.passUnretained(self).toOpaque()
        for command in DarwinCommand.allCases {
            CFNotificationCenterAddObserver(center, me, { _, observer, name, _, _ in
                guard let observer, let raw = name?.rawValue as String?,
                      let command = DarwinCommand(rawValue: raw) else { return }
                Unmanaged<DarwinCommandObserver>.fromOpaque(observer).takeUnretainedValue().handler(command)
            }, command.rawValue as CFString, nil, .deliverImmediately)
        }
    }

    deinit {
        CFNotificationCenterRemoveEveryObserver(
            CFNotificationCenterGetDarwinNotifyCenter(),
            Unmanaged.passUnretained(self).toOpaque()
        )
    }
}
