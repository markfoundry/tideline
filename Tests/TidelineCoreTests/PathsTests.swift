import XCTest
@testable import TidelineCore

final class PathsTests: XCTestCase {
    func testDataDirIsUnderRealHome() {
        XCTAssertTrue(TidelinePaths.dataDir.path.hasSuffix("/Library/Application Support/Tideline"))
        XCTAssertFalse(TidelinePaths.dataDir.path.contains("/Containers/"))
    }
}
