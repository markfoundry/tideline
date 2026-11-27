// swift-tools-version:5.9
import PackageDescription

let package = Package(
    name: "TidelineCore",
    platforms: [.macOS(.v14)],
    products: [
        .library(name: "TidelineCore", targets: ["TidelineCore"]),
        .library(name: "TidelineUI", targets: ["TidelineUI"]),
    ],
    targets: [
        .target(name: "TidelineCore"),
        // The look shared by the widget and the lyrics panel, so they cannot drift apart.
        .target(name: "TidelineUI", dependencies: ["TidelineCore"]),
        .testTarget(name: "TidelineCoreTests", dependencies: ["TidelineCore"]),
    ]
)
