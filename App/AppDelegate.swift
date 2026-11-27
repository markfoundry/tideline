import AppKit
import os
import ServiceManagement
import SwiftUI
import TidelineCore

final class AppDelegate: NSObject, NSApplicationDelegate {
    private let log = Logger(subsystem: "com.priyanshu.tideline", category: "app")
    private let model = PlaybackModel()
    private var statusItem: NSStatusItem?
    private let popover = NSPopover()

    func applicationDidFinishLaunching(_ notification: Notification) {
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

        model.start()
        log.notice("AppDelegate.applicationDidFinishLaunching: launched")
    }

    func applicationWillTerminate(_ notification: Notification) {
        model.stop()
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
        let login = menu.addItem(withTitle: "Launch at login", action: #selector(toggleLaunchAtLogin), keyEquivalent: "")
        login.target = self
        login.state = SMAppService.mainApp.status == .enabled ? .on : .off
        menu.addItem(.separator())
        menu.addItem(withTitle: "Quit Tideline", action: #selector(NSApplication.terminate(_:)), keyEquivalent: "q")
        statusItem?.menu = menu
        button.performClick(nil)
        statusItem?.menu = nil
    }

    @objc private func toggleLaunchAtLogin() {
        do {
            if SMAppService.mainApp.status == .enabled {
                try SMAppService.mainApp.unregister()
            } else {
                try SMAppService.mainApp.register()
            }
        } catch {
            log.error("AppDelegate.toggleLaunchAtLogin: \(error.localizedDescription, privacy: .public)")
        }
    }

    @objc private func openAutomationSettings() {
        if let url = URL(string: "x-apple.systempreferences:com.apple.preference.security?Privacy_Automation") {
            NSWorkspace.shared.open(url)
        }
    }
}
