import Foundation
import ImageIO
import os
import TidelineCore
import UniformTypeIdentifiers

/// Downloads album art once, shrinks it, and saves it where the widget can read it.
/// The widget cannot fetch images itself.
enum ArtService {
    private static let log = Logger(subsystem: "com.priyanshu.tideline", category: "art")
    private static let maxPixels = 512

    static func fileName(for url: URL) -> String {
        let safe = url.lastPathComponent.filter { $0.isLetter || $0.isNumber }
        return "art-\(safe.prefix(60)).jpg"
    }

    static func exists(_ name: String) -> Bool {
        FileManager.default.fileExists(atPath: TidelinePaths.artFile(named: name).path)
    }

    /// Returns the file name inside the data dir, or nil on failure.
    static func fetch(_ url: URL) async -> String? {
        let name = fileName(for: url)
        if exists(name) { return name }
        do {
            var request = URLRequest(url: url)
            request.timeoutInterval = 10
            let (data, _) = try await URLSession.shared.data(for: request)
            guard let jpeg = shrink(data) else { return nil }
            try FileManager.default.createDirectory(at: TidelinePaths.dataDir, withIntermediateDirectories: true)
            try jpeg.write(to: TidelinePaths.artFile(named: name), options: .atomic)
            removeOldArt(keeping: name)
            return name
        } catch {
            log.error("ArtService.fetch: failed \(error.localizedDescription, privacy: .public)")
            return nil
        }
    }

    private static func shrink(_ data: Data) -> Data? {
        guard let source = CGImageSourceCreateWithData(data as CFData, nil) else { return nil }
        let options: [CFString: Any] = [
            kCGImageSourceCreateThumbnailFromImageAlways: true,
            kCGImageSourceCreateThumbnailWithTransform: true,
            kCGImageSourceThumbnailMaxPixelSize: maxPixels,
        ]
        guard let image = CGImageSourceCreateThumbnailAtIndex(source, 0, options as CFDictionary) else { return nil }
        let out = NSMutableData()
        guard let dest = CGImageDestinationCreateWithData(out, UTType.jpeg.identifier as CFString, 1, nil) else { return nil }
        CGImageDestinationAddImage(dest, image, [kCGImageDestinationLossyCompressionQuality: 0.85] as CFDictionary)
        return CGImageDestinationFinalize(dest) ? out as Data : nil
    }

    private static func removeOldArt(keeping name: String) {
        let manager = FileManager.default
        let files = (try? manager.contentsOfDirectory(atPath: TidelinePaths.dataDir.path)) ?? []
        for file in files where file.hasPrefix("art-") && file != name {
            try? manager.removeItem(at: TidelinePaths.artFile(named: file))
        }
    }
}
