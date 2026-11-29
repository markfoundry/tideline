import XCTest
@testable import TidelineCore

private enum ScriptStep {
    case reply(Int, Data, etag: String?)
    case fail
}

/// Everything here runs against a scripted fetcher: no test touches the network.
final class UpdateCheckTests: XCTestCase {
    private let releaseURL = "https://github.com/markfoundry/tideline/releases/tag/v0.2.0"

    private func json(tag: String = "v0.2.0", draft: Bool = false, prerelease: Bool = false,
                      assets: [String] = ["Tideline-macOS-0.2.0.zip", "Tideline-0.2.0.apk", "SHA256SUMS.txt"],
                      page: String? = nil) -> Data {
        let base = "https://github.com/markfoundry/tideline/releases/download/\(tag)"
        let list = assets.map { #"{"name":"\#($0)","browser_download_url":"\#(base)/\#($0)","size":1}"# }.joined(separator: ",")
        let text = #"{"tag_name":"\#(tag)","html_url":"\#(page ?? releaseURL)","draft":\#(draft),"#
            + #""prerelease":\#(prerelease),"body":"notes","assets":[\#(list)]}"#
        return Data(text.utf8)
    }

    private func download(_ tag: String, _ name: String) -> String {
        "https://github.com/markfoundry/tideline/releases/download/\(tag)/\(name)"
    }

    private final class MemoryStore: UpdateStore {
        var cached: UpdateCacheEntry?
        var lastCheck: Date?
    }

    private final class Script {
        var steps: [ScriptStep]
        private(set) var requests: [URLRequest] = []

        init(_ steps: [ScriptStep]) { self.steps = steps }

        var fetcher: ReleaseFetcher {
            { [self] request in
                requests.append(request)
                guard !steps.isEmpty else {
                    XCTFail("unexpected extra request")
                    throw URLError(.badServerResponse)
                }
                switch steps.removeFirst() {
                case let .reply(status, body, etag):
                    let reply = HTTPURLResponse(url: request.url!, statusCode: status, httpVersion: "HTTP/1.1",
                                                headerFields: etag.map { ["ETag": $0] } ?? [:])!
                    return (body, reply)
                case .fail:
                    throw URLError(.notConnectedToInternet)
                }
            }
        }
    }

    private let t0 = Date(timeIntervalSince1970: 1_700_000_000)

    private struct Rig {
        let checker: UpdateChecker
        let script: Script
        let store: MemoryStore
    }

    private func rig(_ current: String, _ steps: [ScriptStep], store: MemoryStore = MemoryStore()) -> Rig {
        let script = Script(steps)
        let date = t0
        let checker = UpdateChecker(currentVersion: current, store: store, fetcher: script.fetcher, now: { date })
        return Rig(checker: checker, script: script, store: store)
    }

    private func status(_ current: String, _ body: Data) -> UpdateStatus {
        ReleaseInfo.parse(body)!.status(current: SemanticVersion(current)!)
    }

    // MARK: release JSON

    func testNewerReleaseWithMacZipIsAvailable() {
        XCTAssertEqual(
            status("0.1.0", json()),
            .available(version: "0.2.0", notesURL: URL(string: releaseURL)!,
                       downloadURL: URL(string: download("v0.2.0", "Tideline-macOS-0.2.0.zip"))!))
    }

    func testReleaseWithoutMacZipIsNotOffered() {
        XCTAssertEqual(status("0.1.0", json(assets: ["Tideline-0.2.0.apk", "SHA256SUMS.txt"])), .upToDate)
        XCTAssertEqual(status("0.1.0", json(assets: [])), .upToDate)
        XCTAssertEqual(status("0.1.0", json(assets: ["Tideline-macOS-0.2.0.zip.sig", "Tideline-macOS-0.2.0.dmg"])),
                       .upToDate)
    }

    func testPicksTheMacZipAmongOtherAssets() {
        let body = json(assets: ["SHA256SUMS.txt", "Tideline-0.2.0.apk", "Tideline-macOS-0.2.0.zip"])
        guard case let .available(_, _, download) = status("0.1.0", body) else { return XCTFail("expected an update") }
        XCTAssertEqual(download.lastPathComponent, "Tideline-macOS-0.2.0.zip")
    }

    func testDraftsAndPrereleasesAreIgnored() {
        XCTAssertEqual(status("0.1.0", json(draft: true)), .upToDate)
        XCTAssertEqual(status("0.1.0", json(prerelease: true)), .upToDate)
        XCTAssertEqual(status("0.1.0", json(tag: "v0.3.0-rc1")), .upToDate, "a prerelease tag is skipped even if the flag is off")
    }

    func testSameOrOlderReleaseIsUpToDate() {
        XCTAssertEqual(status("0.2.0", json()), .upToDate)
        XCTAssertEqual(status("0.3.0", json()), .upToDate)
        XCTAssertEqual(status("v0.2.0", json()), .upToDate)
    }

    func testVersionOrderingUsesNumbers() {
        XCTAssertEqual(status("0.9.0", json(tag: "v0.10.0")),
                       .available(version: "0.10.0", notesURL: URL(string: releaseURL)!,
                                  downloadURL: URL(string: download("v0.10.0", "Tideline-macOS-0.2.0.zip"))!))
        XCTAssertEqual(status("0.10.0", json(tag: "v0.9.0")), .upToDate)
    }

    func testRunningPrereleaseIsOfferedItsFinalRelease() {
        guard case let .available(version, _, _) = status("0.2.0-rc1", json()) else { return XCTFail("expected an update") }
        XCTAssertEqual(version, "0.2.0")
    }

    func testTagPrefixIsOptional() {
        guard case .available = status("0.1.0", json(tag: "0.2.0")) else { return XCTFail("expected an update") }
    }

    func testBadDataIsUnknown() {
        XCTAssertNil(ReleaseInfo.parse(Data("not json".utf8)))
        XCTAssertNil(ReleaseInfo.parse(Data(#"{"message":"Not Found"}"#.utf8)))
        XCTAssertEqual(status("0.1.0", json(tag: "nightly")), .unknown)
        XCTAssertEqual(status("0.1.0", json(page: "http://example.com/plain")), .unknown, "only https links are offered")
    }

    // MARK: fetching, ETag, status codes

    func testFirstCheckSendsHeadersButNoETagAndStoresTheAnswer() async {
        let r = rig("0.1.0", [.reply(200, json(), etag: #"W/"abc""#)])
        let result = await r.checker.check()
        guard case .available = result else { return XCTFail("expected an update, got \(result)") }

        let request = r.script.requests[0]
        XCTAssertEqual(request.url, UpdateEndpoint.latestRelease)
        XCTAssertNil(request.value(forHTTPHeaderField: "If-None-Match"))
        XCTAssertEqual(request.value(forHTTPHeaderField: "User-Agent"), "Tideline/0.1.0 (+https://github.com/markfoundry/tideline)")
        XCTAssertEqual(request.value(forHTTPHeaderField: "Accept"), "application/vnd.github+json")
        XCTAssertNil(request.value(forHTTPHeaderField: "Authorization"))
        XCTAssertEqual(r.store.cached?.etag, #"W/"abc""#)
        XCTAssertEqual(r.store.lastCheck, t0)
    }

    func testSecondCheckSendsETagAndAnswers304FromTheCache() async {
        let r = rig("0.1.0", [.reply(200, json(), etag: #"W/"abc""#), .reply(304, Data(), etag: nil)])
        let first = await r.checker.check()
        let second = await r.checker.check()
        XCTAssertEqual(second, first)
        guard case .available = second else { return XCTFail("expected an update") }
        XCTAssertEqual(r.script.requests[1].value(forHTTPHeaderField: "If-None-Match"), #"W/"abc""#)
        XCTAssertEqual(r.store.cached?.etag, #"W/"abc""#, "a 304 keeps the cached answer")
    }

    func testCachedAnswerIsReEvaluatedForTheVersionNowRunning() async {
        let store = MemoryStore()
        let release = ReleaseInfo.parse(json())!
        store.cached = UpdateCacheEntry(etag: "e1", release: release)
        let r = rig("0.2.0", [.reply(304, Data(), etag: nil)], store: store)
        let result = await r.checker.check()
        XCTAssertEqual(result, .upToDate, "after updating, the cached 0.2.0 release is no longer news")
    }

    func testA304WithoutACachedAnswerIsUnknown() async {
        let r = rig("0.1.0", [.reply(304, Data(), etag: nil)])
        let result = await r.checker.check()
        XCTAssertEqual(result, .unknown)
    }

    func testNoReleasePublishedYetIsUpToDate() async {
        let r = rig("0.1.0", [.reply(404, Data(#"{"message":"Not Found"}"#.utf8), etag: nil)])
        let result = await r.checker.check()
        XCTAssertEqual(result, .upToDate)
        XCTAssertEqual(r.store.lastCheck, t0)
    }

    func testRateLimitAndServerErrorsAreUnknownButCounted() async {
        for status in [403, 429, 500, 503] {
            let r = rig("0.1.0", [.reply(status, Data("{}".utf8), etag: nil)])
            let result = await r.checker.check()
            XCTAssertEqual(result, .unknown, "status \(status)")
            XCTAssertEqual(r.store.lastCheck, t0, "status \(status) is a real answer, so the day counts as checked")
        }
    }

    func testOfflineIsUnknownAndLeavesTheNextLaunchFree() async {
        let r = rig("0.1.0", [.fail])
        let result = await r.checker.check()
        XCTAssertEqual(result, .unknown)
        XCTAssertNil(r.store.lastCheck)
        XCTAssertNil(r.store.cached)
    }

    func testGarbageBodyOn200IsUnknownAndDoesNotPoisonTheCache() async {
        let r = rig("0.1.0", [.reply(200, Data("<html>".utf8), etag: "e")])
        let result = await r.checker.check()
        XCTAssertEqual(result, .unknown)
        XCTAssertNil(r.store.cached)
    }

    func testAnUnparsableRunningVersionIsUnknownWithoutAskingTheNetwork() async {
        let r = rig("dev", [])
        let result = await r.checker.check()
        XCTAssertEqual(result, .unknown)
        XCTAssertTrue(r.script.requests.isEmpty)
    }

    // MARK: throttle

    func testThrottleWindow() {
        let day = UpdateChecker.minimumInterval
        XCTAssertEqual(day, 86_400)
        XCTAssertTrue(UpdateChecker.isDue(lastCheck: nil, now: t0))
        XCTAssertFalse(UpdateChecker.isDue(lastCheck: t0, now: t0))
        XCTAssertFalse(UpdateChecker.isDue(lastCheck: t0, now: t0.addingTimeInterval(day - 1)))
        XCTAssertTrue(UpdateChecker.isDue(lastCheck: t0, now: t0.addingTimeInterval(day)))
        XCTAssertTrue(UpdateChecker.isDue(lastCheck: t0, now: t0.addingTimeInterval(-60)), "a clock set back must not block checks")
    }

    func testAutomaticCheckSkipsWhenDisabledOrRecent() async {
        let store = MemoryStore()
        let r = rig("0.1.0", [], store: store)
        let disabled = await r.checker.checkIfDue(enabled: false)
        XCTAssertNil(disabled)

        store.lastCheck = t0.addingTimeInterval(-3600)
        let recent = await r.checker.checkIfDue(enabled: true)
        XCTAssertNil(recent)
        XCTAssertTrue(r.script.requests.isEmpty, "no request when the switch is off or the last check was an hour ago")
    }

    func testAutomaticCheckRunsOnceADayHasPassed() async {
        let store = MemoryStore()
        store.lastCheck = t0.addingTimeInterval(-25 * 3600)
        let r = rig("0.1.0", [.reply(200, json(), etag: "e")], store: store)
        let result = await r.checker.checkIfDue(enabled: true)
        guard case .available? = result else { return XCTFail("expected an update, got \(String(describing: result))") }
        XCTAssertEqual(r.script.requests.count, 1)
        XCTAssertEqual(store.lastCheck, t0)
        let again = await r.checker.checkIfDue(enabled: true)
        XCTAssertNil(again, "checked just now")
    }

    func testCachedStatusNeedsNoNetworkAndFollowsTheRunningVersion() {
        let store = MemoryStore()
        store.cached = UpdateCacheEntry(etag: "e", release: ReleaseInfo.parse(json())!)
        let old = rig("0.1.0", [], store: store)
        guard case .available? = old.checker.cachedStatus() else { return XCTFail("expected the cached update") }
        let updated = rig("0.2.0", [], store: store)
        XCTAssertEqual(updated.checker.cachedStatus(), .upToDate)
        XCTAssertNil(rig("0.1.0", []).checker.cachedStatus(), "nothing cached, nothing to say")
        XCTAssertTrue(old.script.requests.isEmpty && updated.script.requests.isEmpty)
    }

    func testManualCheckIgnoresTheThrottle() async {
        let store = MemoryStore()
        store.lastCheck = t0
        let r = rig("0.1.0", [.reply(200, json(), etag: "e")], store: store)
        _ = await r.checker.check()
        XCTAssertEqual(r.script.requests.count, 1)
    }
}
