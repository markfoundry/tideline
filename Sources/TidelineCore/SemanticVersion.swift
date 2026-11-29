import Foundation

/// A version such as 1.2.3 or 1.2.3-rc.1, ordered by semantic versioning precedence. A leading "v" and
/// build metadata after "+" are accepted and ignored, and "1.2" means 1.2.0.
public struct SemanticVersion: Equatable, Hashable, Comparable, CustomStringConvertible {
    public let major: Int
    public let minor: Int
    public let patch: Int
    /// The dot-separated identifiers after the hyphen, empty for a final release.
    public let prerelease: [String]

    public var isPrerelease: Bool { !prerelease.isEmpty }

    public var description: String {
        let core = "\(major).\(minor).\(patch)"
        return prerelease.isEmpty ? core : core + "-" + prerelease.joined(separator: ".")
    }

    public init?(_ text: String) {
        var rest = Substring(text.trimmingCharacters(in: .whitespacesAndNewlines))
        if rest.first == "v" || rest.first == "V" { rest = rest.dropFirst() }
        if let plus = rest.firstIndex(of: "+") { rest = rest[..<plus] }

        var identifiers: [String] = []
        if let dash = rest.firstIndex(of: "-") {
            identifiers = rest[rest.index(after: dash)...].split(separator: ".", omittingEmptySubsequences: false).map(String.init)
            guard identifiers.allSatisfy(Self.isValidIdentifier) else { return nil }
            rest = rest[..<dash]
        }

        let numbers = rest.split(separator: ".", omittingEmptySubsequences: false).map { Self.isDigits($0) ? Int($0) : nil }
        guard (1...3).contains(numbers.count), numbers.allSatisfy({ $0 != nil }) else { return nil }
        let values = numbers.compactMap { $0 } + [0, 0]
        major = values[0]
        minor = values[1]
        patch = values[2]
        prerelease = identifiers
    }

    public static func < (lhs: SemanticVersion, rhs: SemanticVersion) -> Bool {
        let left = [lhs.major, lhs.minor, lhs.patch]
        let right = [rhs.major, rhs.minor, rhs.patch]
        if left != right { return left.lexicographicallyPrecedes(right) }
        // Same numbers: a final release outranks any prerelease of it.
        if lhs.prerelease.isEmpty || rhs.prerelease.isEmpty { return !lhs.prerelease.isEmpty && rhs.prerelease.isEmpty }
        for (a, b) in zip(lhs.prerelease, rhs.prerelease) where a != b {
            switch (Int(a), Int(b)) {
            case let (x?, y?): return x < y
            case (_?, nil): return true // numeric identifiers rank below alphanumeric ones
            case (nil, _?): return false
            default: return a.utf8.lexicographicallyPrecedes(b.utf8)
            }
        }
        return lhs.prerelease.count < rhs.prerelease.count
    }

    private static func isDigits(_ text: Substring) -> Bool {
        !text.isEmpty && text.allSatisfy { $0 >= "0" && $0 <= "9" }
    }

    /// Letters, digits and hyphens; a number may not have a leading zero (so "01" and "1" cannot both exist).
    private static func isValidIdentifier(_ text: String) -> Bool {
        guard !text.isEmpty, text.allSatisfy({ $0.isASCII && ($0.isLetter || $0.isNumber || $0 == "-") }) else { return false }
        return !(isDigits(Substring(text)) && text.count > 1 && text.hasPrefix("0"))
    }
}
