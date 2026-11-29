import AppKit
import SwiftUI
import TidelineCore

/// Keeps the update check's ETag, cached release and last-check time in UserDefaults.
final class DefaultsUpdateStore: UpdateStore {
    private let defaults = UserDefaults.standard
    private let cacheKey = "updateCache"
    private let lastCheckKey = "updateLastCheck"

    var cached: UpdateCacheEntry? {
        get { defaults.data(forKey: cacheKey).flatMap { try? JSONDecoder().decode(UpdateCacheEntry.self, from: $0) } }
        set { defaults.set(newValue.flatMap { try? JSONEncoder().encode($0) }, forKey: cacheKey) }
    }

    var lastCheck: Date? {
        get { defaults.object(forKey: lastCheckKey) as? Date }
        set { defaults.set(newValue, forKey: lastCheckKey) }
    }
}

/// Runs the update check for the UI. It only ever opens the release page: Tideline does not replace itself,
/// because an ad-hoc signed app would lose its macOS permissions. The methods run on the main actor, which is
/// where the published state changes.
final class UpdateModel: ObservableObject {
    /// The last result worth showing. nil until a check has run or an automatic check found an update.
    @Published private(set) var status: UpdateStatus?
    @Published private(set) var isChecking = false
    let currentVersion: String

    private let checker: UpdateChecker
    // No URL cache, so a 304 reaches the checker instead of being answered from a local copy.
    private static let session: URLSession = {
        let configuration = URLSessionConfiguration.ephemeral
        configuration.urlCache = nil
        return URLSession(configuration: configuration)
    }()

    init(version: String = Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "0.0.0") {
        currentVersion = version
        checker = UpdateChecker(currentVersion: version, store: DefaultsUpdateStore(), fetcher: { try await Self.session.data(for: $0) })
    }

    /// For the preview tool: a model with fixed state that is never asked to check.
    convenience init(preview status: UpdateStatus?, isChecking: Bool = false, version: String = "0.1.0") {
        self.init(version: version)
        self.status = status
        self.isChecking = isChecking
    }

    /// "Check for updates...": always asks, and shows every outcome.
    @MainActor func checkNow() async {
        guard !isChecking else { return }
        isChecking = true
        status = await checker.check()
        isChecking = false
    }

    /// At launch, with the switch on: shows an update found earlier, then asks GitHub at most once a day.
    /// Stays quiet unless there is an update.
    @MainActor func checkAtLaunch() async {
        guard !isChecking, Prefs.checkForUpdatesAutomatically else { return }
        isChecking = true
        if let cached = checker.cachedStatus(), case .available = cached { status = cached }
        if let result = await checker.checkIfDue(enabled: true), case .available = result {
            status = result
        }
        isChecking = false
    }

    func openReleasePage() {
        if case let .available(_, notesURL, _)? = status { NSWorkspace.shared.open(notesURL) }
    }
}

/// The update rows of the settings window: switch, check button with the last result, and Download when there is one.
struct UpdateSection: View {
    @ObservedObject var updates: UpdateModel
    @AppStorage(Prefs.checkForUpdatesKey) private var checkAutomatically = true

    var body: some View {
        Section("Updates") {
            Toggle("Check for updates automatically", isOn: $checkAutomatically)
                .accessibilityIdentifier("settings-update-auto-toggle")
            HStack {
                result
                Spacer()
                Button("Check now") { Task { await updates.checkNow() } }
                    .disabled(updates.isChecking)
                    .accessibilityIdentifier("settings-update-check-btn")
            }
            if !updates.isChecking, case let .available(version, _, _)? = updates.status {
                HStack {
                    Label {
                        Text("Update available: v\(version)")
                    } icon: {
                        Image(systemName: "arrow.down.circle.fill").foregroundStyle(Color.accentColor)
                    }
                    Spacer()
                    Button("Download", action: updates.openReleasePage)
                        .buttonStyle(.borderedProminent)
                        .accessibilityIdentifier("settings-update-download-btn")
                }
            }
        }
    }

    /// The answer to the last check, or the running version when there is nothing to report.
    @ViewBuilder private var result: some View {
        if updates.isChecking {
            HStack(spacing: 6) {
                ProgressView().controlSize(.small)
                Text("Checking…")
            }
            .foregroundStyle(.secondary)
        } else {
            switch updates.status {
            case .upToDate?:
                Text("You're up to date.").foregroundStyle(.secondary)
            case .unknown?:
                Text("Couldn't check. Try again later.").foregroundStyle(.secondary)
            case .available?, nil:
                Text("Version \(updates.currentVersion)").foregroundStyle(.secondary)
            }
        }
    }
}
