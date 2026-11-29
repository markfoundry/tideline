import XCTest
@testable import TidelineCore

final class SemanticVersionTests: XCTestCase {
    private func v(_ text: String, file: StaticString = #filePath, line: UInt = #line) -> SemanticVersion {
        guard let version = SemanticVersion(text) else {
            XCTFail("'\(text)' did not parse", file: file, line: line)
            return SemanticVersion("0.0.0")!
        }
        return version
    }

    func testParsesPlainAndPrefixedVersions() {
        XCTAssertEqual(v("1.2.3").description, "1.2.3")
        XCTAssertEqual(v("v1.2.3").description, "1.2.3")
        XCTAssertEqual(v("V1.2.3").description, "1.2.3")
        XCTAssertEqual(v("  v1.2.3\n").description, "1.2.3")
        XCTAssertEqual(v("1.2").description, "1.2.0")
        XCTAssertEqual(v("3").description, "3.0.0")
        XCTAssertEqual(v("1.2.3+build.5").description, "1.2.3")
        XCTAssertEqual(v("v0.2.0-rc.1+abc").description, "0.2.0-rc.1")
    }

    func testRejectsGarbage() {
        for text in ["", "v", "latest", "1.x.3", "1.2.3.4", "1..3", "-1.2.3", "1.2.3-", "1.2.3-rc..1", "1.2.3-rc_1",
                     "1.2.3-01", "1.2.3-é", "99999999999999999999.0.0", "v-1"] {
            XCTAssertNil(SemanticVersion(text), "'\(text)' should not parse")
        }
    }

    func testNumbersCompareAsNumbersNotText() {
        XCTAssertGreaterThan(v("0.10.0"), v("0.9.0"))
        XCTAssertGreaterThan(v("1.2.10"), v("1.2.9"))
        XCTAssertGreaterThan(v("1.0.0"), v("0.99.99"))
        XCTAssertGreaterThan(v("10.0.0"), v("9.9.9"))
        XCTAssertLessThan(v("0.1.0"), v("0.1.1"))
    }

    func testFinalReleaseOutranksItsPrereleases() {
        XCTAssertGreaterThan(v("1.0.0"), v("1.0.0-rc.1"))
        XCTAssertLessThan(v("1.0.0-rc.1"), v("1.0.0"))
        XCTAssertGreaterThan(v("1.0.1-rc.1"), v("1.0.0"))
        XCTAssertFalse(v("1.0.0") < v("1.0.0"))
    }

    func testPrereleaseIdentifiersFollowSemverOrder() {
        // The example chain from the semver spec.
        let chain = ["1.0.0-alpha", "1.0.0-alpha.1", "1.0.0-alpha.beta", "1.0.0-beta", "1.0.0-beta.2", "1.0.0-beta.11",
                     "1.0.0-rc.1", "1.0.0"].map { v($0) }
        for (lower, higher) in zip(chain, chain.dropFirst()) {
            XCTAssertLessThan(lower, higher, "\(lower) should be below \(higher)")
            XCTAssertFalse(higher < lower)
        }
        // Text identifiers compare as text, so rc10 sorts before rc2; only whole-number identifiers compare as numbers.
        XCTAssertLessThan(v("1.0.0-rc10"), v("1.0.0-rc2"))
        XCTAssertLessThan(v("1.0.0-rc.2"), v("1.0.0-rc.10"))
    }

    func testEqualityIgnoresPrefixBuildAndMissingParts() {
        XCTAssertEqual(v("1.0"), v("v1.0.0"))
        XCTAssertEqual(v("1.2.3+a"), v("1.2.3+b"))
        XCTAssertNotEqual(v("1.2.3-rc.1"), v("1.2.3"))
        XCTAssertEqual(Set([v("1.0"), v("1.0.0"), v("v1")]).count, 1)
    }

    func testIsPrerelease() {
        XCTAssertTrue(v("0.2.0-dryrun").isPrerelease)
        XCTAssertFalse(v("0.2.0").isPrerelease)
    }
}
