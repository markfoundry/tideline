import AppKit
import os
import ServiceManagement
import SwiftUI
import TidelineUI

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

/// What the header says about Spotify, from what the playback model already knows.
private enum SpotifyStatus {
    case connected, waiting, accessOff

    init(_ model: PlaybackModel) {
        if model.accessDenied {
            self = .accessOff
        } else if model.nowPlaying != nil {
            self = .connected
        } else {
            self = .waiting
        }
    }

    var text: String {
        switch self {
        case .connected: "Connected to Spotify"
        case .waiting: "Waiting for Spotify"
        case .accessOff: "Spotify access is off. Allow it in System Settings > Privacy & Security > Automation."
        }
    }

    var dot: Color {
        switch self {
        case .connected: Color(red: 0.12, green: 0.84, blue: 0.38)
        case .waiting: .gray
        case .accessOff: .orange
        }
    }
}

/// App icon, name, version and Spotify state on the glass backdrop the widget uses.
private struct SettingsHeader: View {
    let version: String
    let spotify: SpotifyStatus
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        let palette = GlassPalette(scheme)
        HStack(alignment: .center, spacing: 14) {
            icon
            VStack(alignment: .leading, spacing: 2) {
                Text("Tideline").font(.system(size: 20, weight: .semibold)).foregroundStyle(palette.fg)
                Text("Version \(version)").font(.system(size: 12)).foregroundStyle(palette.fg2)
                HStack(alignment: .firstTextBaseline, spacing: 6) {
                    Circle().fill(spotify.dot).frame(width: 6, height: 6)
                    Text(spotify.text).fixedSize(horizontal: false, vertical: true)
                }
                .font(.system(size: 12)).foregroundStyle(palette.fg2)
                .padding(.top, 4)
            }
            Spacer(minLength: 0)
        }
        .padding(.horizontal, 20)
        .padding(.vertical, 18)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background { GlassBackdrop(art: nil) }
        .accessibilityElement(children: .combine)
    }

    /// The app icon once the bundle has one. Until then macOS would show its generic placeholder, so use the
    /// product's own tile.
    @ViewBuilder private var icon: some View {
        let info = Bundle.main
        if info.object(forInfoDictionaryKey: "CFBundleIconName") != nil || info.object(forInfoDictionaryKey: "CFBundleIconFile") != nil {
            Image(nsImage: NSApp.applicationIconImage).resizable().frame(width: 56, height: 56)
        } else {
            ArtworkImage(art: nil, size: 56, radius: 13)
        }
    }
}

/// Shown when Tideline is opened again (Spotlight, Applications). It is the way back if the menu bar
/// icon is hidden, since the app has no Dock icon.
struct SettingsView: View {
    @AppStorage(Prefs.showMenuBarIconKey) private var showMenuBarIcon = true
    @State private var launchAtLogin = LaunchAtLogin.isEnabled
    @ObservedObject var updates: UpdateModel
    @ObservedObject var model: PlaybackModel
    let openLyrics: () -> Void

    var body: some View {
        VStack(spacing: 0) {
            SettingsHeader(version: updates.currentVersion, spotify: SpotifyStatus(model))
            Form {
                Section {
                    Toggle("Show Tideline in the menu bar", isOn: $showMenuBarIcon)
                        .accessibilityIdentifier("settings-menubar-toggle")
                } header: {
                    Text("Menu bar")
                } footer: {
                    Text("The widget keeps working when the icon is hidden. Open Tideline from Spotlight to get back here.")
                }
                Section {
                    Toggle("Launch at login", isOn: $launchAtLogin)
                        .onChange(of: launchAtLogin) { _, enabled in LaunchAtLogin.set(enabled) }
                        .accessibilityIdentifier("settings-login-toggle")
                } header: {
                    Text("Startup")
                } footer: {
                    Text("The widget buttons only work while Tideline is running.")
                }
                UpdateSection(updates: updates)
            }
            .formStyle(.grouped)
            .scrollDisabled(true)
            HStack {
                Button("Open lyrics window", action: openLyrics)
                    .accessibilityIdentifier("settings-open-lyrics-btn")
                Spacer()
                Button("Quit Tideline") { NSApp.terminate(nil) }
                    .accessibilityIdentifier("settings-quit-btn")
            }
            .padding(.horizontal, 20)
            .padding(.bottom, 18)
        }
        .frame(width: 400)
        .fixedSize(horizontal: false, vertical: true)
    }
}
