import XCTest
@testable import TidelineCore

final class LRCTests: XCTestCase {
    func testParsesTimestampsAndText() {
        let lines = LRCParser.parse("[00:07.14] First line\n[01:02.5] Second\n[10:00] Third")
        XCTAssertEqual(lines, [
            LyricLine(startMs: 7140, text: "First line"),
            LyricLine(startMs: 62500, text: "Second"),
            LyricLine(startMs: 600_000, text: "Third"),
        ])
    }

    func testThreeDigitFractionAndMultipleStamps() {
        let lines = LRCParser.parse("[00:01.123][00:30.00] Chorus")
        XCTAssertEqual(lines, [LyricLine(startMs: 1123, text: "Chorus"), LyricLine(startMs: 30000, text: "Chorus")])
    }

    func testSkipsMetadataAndGarbage() {
        let text = "[ar:Someone]\n[ti:Title]\n[length: 03:48]\nno stamp here\n[00:05.00] Real"
        XCTAssertEqual(LRCParser.parse(text), [LyricLine(startMs: 5000, text: "Real")])
    }

    func testKeepsBlankInstrumentalLinesAndSorts() {
        let lines = LRCParser.parse("[00:20.00] B\n[00:10.00]\n[00:05.00] A")
        XCTAssertEqual(lines.map(\.startMs), [5000, 10000, 20000])
        XCTAssertEqual(lines[1].text, "")
    }

    func testHandlesCRLF() {
        XCTAssertEqual(LRCParser.parse("[00:01.00] A\r\n[00:02.00] B\r\n").count, 2)
    }
}
