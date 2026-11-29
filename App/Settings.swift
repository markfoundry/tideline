import AppKit
import os
import ServiceManagement
import SwiftUI

enum Prefs {
    static let showMenuBarIconKey = "showMenuBarIcon"
    static let hiddenNoteShownKey = "hiddenNoteShown"
    static let checkForUpdatesKey = "checkForUpdatesAutomatically"

    static func registerDefaults() {
        UserDefaults.standard.register(defaults: [showMenuBarIconKey: true, checkForUpdatesKey: true])
    }

    static var showMenuBarIcon: Bool {
        get { UserDefaults.standard.bool(forKey: showMenuBarIconKey) }
        set { UserDefaults.standard.set(newValue, forKey: showMenuBarIconKey) }
    }

    static var checkForUpdatesAutomatically: Bool { UserDefaults.standard.bool(forKey: checkForUpdatesKey) }
}

enum LaunchAtLogin {
    private static let log = Logger(subsystem: "com.priyanshu.tideline", category: "login")

    static var isEnabled: Bool { SMAppService.mainApp.status == .enabled }

    static func set(_ enabled: Bool) {
        do {
            if enabled {
                try SMAppService.mainApp.register()
            } else {
                try SMAppService.mainApp.unregister()
            }
        } catch {
            log.error("LaunchAtLogin.set: \(error.localizedDescription, privacy: .public)")
        }
    }
}

/// Shown when Tideline is opened again (Spotlight, Applications). It is the way back if the menu bar
/// icon is hidden, since the app has no Dock icon.
struct SettingsView: View {
    @AppStorage(Prefs.showMenuBarIconKey) private var showMenuBarIcon = true
    @State private var launchAtLogin = LaunchAtLogin.isEnabled
    @ObservedObject var updates: UpdateModel
    let openLyrics: () -> Void

    var body: some View {
        Form {
            Section {
                Toggle("Show Tideline in the menu bar", isOn: $showMenuBarIcon)
                Text("Turn it off if the macOS media controls are enough. The widget keeps working. "
                     + "Open Tideline again from Spotlight to get back to this window.")
                    .font(.caption).foregroundStyle(.secondary)
                Toggle("Launch at login", isOn: $launchAtLogin)
                    .onChange(of: launchAtLogin) { _, enabled in LaunchAtLogin.set(enabled) }
            }
            UpdateSection(updates: updates)
            Section {
                HStack {
                    Button("Open lyrics window", action: openLyrics)
                    Spacer()
                    Button("Quit Tideline") { NSApp.terminate(nil) }
                }
            }
        }
        .formStyle(.grouped)
        .frame(width: 400)
        .fixedSize(horizontal: false, vertical: true)
    }
}
