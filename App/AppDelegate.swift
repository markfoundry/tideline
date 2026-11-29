import AppKit
import os
import SwiftUI
import TidelineCore

final class AppDelegate: NSObject, NSApplicationDelegate {
    private let log = Logger(subsystem: "com.priyanshu.tideline", category: "app")
    private let model = PlaybackModel()
    private let updates = UpdateModel()
    private var statusItem: NSStatusItem?
    private let popover = NSPopover()
    private var settingsWindow: NSWindow?
    private var lyricsWindow: NSWindow?

    func applicationDidFinishLaunching(_ notification: Notification) {
        Prefs.registerDefaults()
        try? FileManager.default.createDirectory(at: TidelinePaths.dataDir, withIntermediateDirectories: true)

        popover.behavior = .transient
        popover.contentSize = NSSize(width: 364, height: 440)
        popover.contentViewController = NSHostingController(rootView: PanelView(model: model))

        let item = NSStatusBar.system.statusItem(withLength: NSStatusItem.squareLength)
        item.button?.image = NSImage(systemSymbolName: "music.note", accessibilityDescription: "Tideline")
        item.button?.target = self
        item.button?.action = #selector(statusClicked(_:))
        item.button?.sendAction(on: [.leftMouseUp, .rightMouseUp])
        statusItem = item
        applyMenuBarVisibility()
        NotificationCenter.default.addObserver(self, selector: #selector(applyMenuBarVisibility),
                                               name: UserDefaults.didChangeNotification, object: nil)

        model.start()
        Task { await updates.checkAtLaunch() }
        log.notice("AppDelegate.applicationDidFinishLaunching: launched")
    }

    func applicationWillTerminate(_ notification: Notification) {
        model.stop()
    }

    /// A tap on the widget (outside its buttons) arrives here as tideline://open-spotify.
    func application(_ application: NSApplication, open urls: [URL]) {
        for url in urls where url.scheme == "tideline" && url.host == "open-spotify" {
            SpotifyClient.openApp()
        }
    }

    /// Opening Tideline again (Spotlight, Applications) shows settings. With the icon hidden and no Dock
    /// icon, this is the only way back.
    func applicationShouldHandleReopen(_ sender: NSApplication, hasVisibleWindows flag: Bool) -> Bool {
        showSettings()
        return false
    }

    @objc private func applyMenuBarVisibility() {
        let visible = Prefs.showMenuBarIcon
        statusItem?.isVisible = visible
        if !visible { popover.performClose(nil) }
    }

    private func showSettings() {
        if settingsWindow == nil {
            let settings = SettingsView(updates: updates, model: model) { [weak self] in self?.showLyricsWindow() }
            let controller = NSHostingController(rootView: settings)
            let window = NSWindow(contentViewController: controller)
            window.title = "Tideline"
            window.styleMask = [.titled, .closable]
            window.isReleasedWhenClosed = false
            window.center()
            settingsWindow = window
        }
        model.refresh()
        settingsWindow?.makeKeyAndOrderFront(nil)
        NSApp.activate(ignoringOtherApps: true)
    }

    /// The lyrics panel as a normal floating window, for when the menu bar icon is hidden.
    private func showLyricsWindow() {
        if lyricsWindow == nil {
            let window = NSWindow(contentViewController: NSHostingController(rootView: PanelView(model: model)))
            window.title = "Tideline lyrics"
            window.styleMask = [.titled, .closable]
            window.isMovableByWindowBackground = true
            window.level = .floating
            window.isReleasedWhenClosed = false
            window.setContentSize(PanelView.size)
            window.center()
            lyricsWindow = window
        }
        model.refresh()
        lyricsWindow?.makeKeyAndOrderFront(nil)
        NSApp.activate(ignoringOtherApps: true)
    }

    @objc private func statusClicked(_ sender: NSStatusBarButton) {
        if NSApp.currentEvent?.type == .rightMouseUp {
            showMenu(from: sender)
        } else if popover.isShown {
            popover.performClose(nil)
        } else {
            model.refresh()
            popover.show(relativeTo: sender.bounds, of: sender, preferredEdge: .minY)
            NSApp.activate(ignoringOtherApps: true)
        }
    }

    private func showMenu(from button: NSStatusBarButton) {
        let menu = NSMenu()
        if model.accessDenied {
            menu.addItem(withTitle: "Allow Spotify access…", action: #selector(openAutomationSettings), keyEquivalent: "").target = self
            menu.addItem(.separator())
        }
        let icon = menu.addItem(withTitle: "Show in menu bar", action: #selector(toggleMenuBarIcon), keyEquivalent: "")
        icon.target = self
        icon.state = Prefs.showMenuBarIcon ? .on : .off
        let login = menu.addItem(withTitle: "Launch at login", action: #selector(toggleLaunchAtLogin), keyEquivalent: "")
        login.target = self
        login.state = LaunchAtLogin.isEnabled ? .on : .off
        menu.addItem(.separator())
        if case let .available(version, _, _)? = updates.status {
            menu.addItem(withTitle: "Update available: v\(version)", action: #selector(openUpdatePage), keyEquivalent: "").target = self
        }
        menu.addItem(withTitle: "Check for updates…", action: #selector(checkForUpdates), keyEquivalent: "").target = self
        menu.addItem(.separator())
        menu.addItem(withTitle: "Quit Tideline", action: #selector(NSApplication.terminate(_:)), keyEquivalent: "q")
        statusItem?.menu = menu
        button.performClick(nil)
        statusItem?.menu = nil
    }

    @objc private func toggleMenuBarIcon() {
        Prefs.showMenuBarIcon.toggle()
        guard !Prefs.showMenuBarIcon, !UserDefaults.standard.bool(forKey: Prefs.hiddenNoteShownKey) else { return }
        UserDefaults.standard.set(true, forKey: Prefs.hiddenNoteShownKey)
        let alert = NSAlert()
        alert.messageText = "Tideline is hidden from the menu bar"
        alert.informativeText = "The widget keeps working. To bring the icon back, open Tideline again from Spotlight or Applications."
        alert.runModal()
    }

    /// The result shows in the settings window, so open it.
    @objc private func checkForUpdates() {
        showSettings()
        Task { await updates.checkNow() }
    }

    @objc private func openUpdatePage() {
        updates.openReleasePage()
    }

    @objc private func toggleLaunchAtLogin() {
        LaunchAtLogin.set(!LaunchAtLogin.isEnabled)
    }

    @objc private func openAutomationSettings() {
        if let url = URL(string: "x-apple.systempreferences:com.apple.preference.security?Privacy_Automation") {
            NSWorkspace.shared.open(url)
        }
    }
}
