import Foundation

/// What the update check found. `unknown` covers every failure (offline, rate limit, bad data).
public enum UpdateStatus: Equatable {
    case upToDate
    case available(version: String, notesURL: URL, downloadURL: URL)
    case unknown
}

/// A file attached to a release.
public struct ReleaseAsset: Codable, Equatable {
    public var name: String
    public var downloadURL: URL

    public init(name: String, downloadURL: URL) {
        self.name = name
        self.downloadURL = downloadURL
    }

    enum CodingKeys: String, CodingKey {
        case name
        case downloadURL = "browser_download_url"
    }
}

/// The part of GitHub's release JSON the check uses. It is also what gets cached, under the same key names.
public struct ReleaseInfo: Codable, Equatable {
    public var tagName: String
    public var pageURL: URL
    public var draft: Bool
    public var prerelease: Bool
    public var assets: [ReleaseAsset]

    public init(tagName: String, pageURL: URL, draft: Bool = false, prerelease: Bool = false, assets: [ReleaseAsset] = []) {
        self.tagName = tagName
        self.pageURL = pageURL
        self.draft = draft
        self.prerelease = prerelease
        self.assets = assets
    }

    enum CodingKeys: String, CodingKey {
        case tagName = "tag_name"
        case pageURL = "html_url"
        case draft, prerelease, assets
    }

    public init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        tagName = try c.decode(String.self, forKey: .tagName)
        pageURL = try c.decode(URL.self, forKey: .pageURL)
        draft = try c.decodeIfPresent(Bool.self, forKey: .draft) ?? false
        prerelease = try c.decodeIfPresent(Bool.self, forKey: .prerelease) ?? false
        assets = try c.decodeIfPresent([ReleaseAsset].self, forKey: .assets) ?? []
    }

    public static func parse(_ data: Data) -> ReleaseInfo? {
        try? JSONDecoder().decode(ReleaseInfo.self, from: data)
    }

    /// Decides what a release means for the version that is running. Drafts and prereleases are ignored, and a
    /// newer release without a macOS download is not offered, so both read as "up to date".
    public func status(current: SemanticVersion) -> UpdateStatus {
        if draft || prerelease { return .upToDate }
        guard let latest = SemanticVersion(tagName) else { return .unknown }
        if latest.isPrerelease || latest <= current { return .upToDate }
        guard let asset = assets.first(where: { $0.name.hasPrefix("Tideline-macOS-") && $0.name.hasSuffix(".zip") }) else {
            return .upToDate
        }
        guard pageURL.scheme == "https", asset.downloadURL.scheme == "https" else { return .unknown }
        return .available(version: latest.description, notesURL: pageURL, downloadURL: asset.downloadURL)
    }
}

public enum UpdateEndpoint {
    public static let latestRelease = URL(string: "https://api.github.com/repos/markfoundry/tideline/releases/latest")!

    /// An unauthenticated request. A saved ETag makes GitHub answer 304 (which is also free of rate limit) when nothing changed.
    public static func request(etag: String?, appVersion: String) -> URLRequest {
        var request = URLRequest(url: latestRelease, cachePolicy: .reloadIgnoringLocalCacheData, timeoutInterval: 15)
        request.setValue("application/vnd.github+json", forHTTPHeaderField: "Accept")
        request.setValue("2022-11-28", forHTTPHeaderField: "X-GitHub-Api-Version")
        request.setValue("Tideline/\(appVersion) (+https://github.com/markfoundry/tideline)", forHTTPHeaderField: "User-Agent")
        if let etag { request.setValue(etag, forHTTPHeaderField: "If-None-Match") }
        return request
    }
}

/// Same shape as `URLSession.data(for:)`, so the app passes the real one and tests pass a script.
public typealias ReleaseFetcher = (URLRequest) async throws -> (Data, URLResponse)

public struct UpdateCacheEntry: Codable, Equatable {
    public var etag: String
    public var release: ReleaseInfo

    public init(etag: String, release: ReleaseInfo) {
        self.etag = etag
        self.release = release
    }
}

/// Where the check keeps its state between launches (UserDefaults in the app).
public protocol UpdateStore: AnyObject {
    var cached: UpdateCacheEntry? { get set }
    var lastCheck: Date? { get set }
}

public final class UpdateChecker {
    public static let minimumInterval: TimeInterval = 24 * 60 * 60

    private let currentVersion: String
    private let store: UpdateStore
    private let fetcher: ReleaseFetcher
    private let now: () -> Date

    public init(currentVersion: String, store: UpdateStore, fetcher: @escaping ReleaseFetcher, now: @escaping () -> Date = Date.init) {
        self.currentVersion = currentVersion
        self.store = store
        self.fetcher = fetcher
        self.now = now
    }

    /// True when no check has happened for a day. A clock that moved backwards counts as due.
    public static func isDue(lastCheck: Date?, now: Date, interval: TimeInterval = minimumInterval) -> Bool {
        guard let lastCheck else { return true }
        return now < lastCheck || now.timeIntervalSince(lastCheck) >= interval
    }

    /// What the last answer from GitHub means for the version running now, without any network. This is how a banner
    /// survives a restart, and how an app that was just updated stops offering the version it now is.
    public func cachedStatus() -> UpdateStatus? {
        guard let current = SemanticVersion(currentVersion), let release = store.cached?.release else { return nil }
        return release.status(current: current)
    }

    /// The automatic check: nothing happens when it is switched off or ran within the last day.
    public func checkIfDue(enabled: Bool) async -> UpdateStatus? {
        guard enabled, Self.isDue(lastCheck: store.lastCheck, now: now()) else { return nil }
        return await check()
    }

    /// Asks GitHub for the latest release. 404 means nothing is published yet, so there is nothing newer.
    /// A request that fails to reach GitHub leaves the last-check time alone, so the next launch tries again.
    public func check() async -> UpdateStatus {
        guard let current = SemanticVersion(currentVersion) else { return .unknown }
        let cached = store.cached
        let request = UpdateEndpoint.request(etag: cached?.etag, appVersion: currentVersion)

        let data: Data
        let response: HTTPURLResponse
        do {
            let (body, reply) = try await fetcher(request)
            guard let http = reply as? HTTPURLResponse else { return .unknown }
            data = body
            response = http
        } catch {
            return .unknown
        }
        store.lastCheck = now()

        switch response.statusCode {
        case 200:
            guard let release = ReleaseInfo.parse(data) else { return .unknown }
            store.cached = response.value(forHTTPHeaderField: "ETag").map { UpdateCacheEntry(etag: $0, release: release) }
            return release.status(current: current)
        case 304:
            return cached?.release.status(current: current) ?? .unknown
        case 404:
            return .upToDate
        default:
            return .unknown
        }
    }
}
