import Foundation
import AVFoundation
import SwiftUI
import UniformTypeIdentifiers

struct LosslessAttachmentMeta {
    let fileName: String
    let mimeType: String
    let sizeBytes: Int64
    let width: Int64?
    let height: Int64?
    let durationMs: Int64?
    let localFilePath: String
    let messageType: MessageType

    var is4k: Bool {
        let w = width ?? 0
        let h = height ?? 0
        return max(w, h) >= 3840 || min(w, h) >= 2160
    }
}

struct OriginalMediaFileTransferable: Transferable {
    let url: URL

    static var transferRepresentation: some TransferRepresentation {
        FileRepresentation(contentType: .item) { item in
            SentTransferredFile(item.url)
        } importing: { received in
            let folder = try LosslessMediaHelper.attachmentsDirectory()
            let ext = received.file.pathExtension
            let cleanBase = received.file.deletingPathExtension().lastPathComponent
            let destName = "\(Int(Date().timeIntervalSince1970 * 1000))_\(cleanBase).\(ext)"
            let dest = folder.appendingPathComponent(destName)
            if FileManager.default.fileExists(atPath: dest.path) {
                try FileManager.default.removeItem(at: dest)
            }
            try FileManager.default.copyItem(at: received.file, to: dest)
            return Self(url: dest)
        }
    }
}

enum LosslessMediaHelper {
    static func attachmentsDirectory() throws -> URL {
        let docs = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]
        let dir = docs.appendingPathComponent("RonaAttachments", isDirectory: true)
        if !FileManager.default.fileExists(atPath: dir.path) {
            try FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        }
        return dir
    }

    static func copyDocumentLosslessly(from sourceURL: URL) async throws -> LosslessAttachmentMeta {
        let accessed = sourceURL.startAccessingSecurityScopedResource()
        defer {
            if accessed { sourceURL.stopAccessingSecurityScopedResource() }
        }
        let dir = try attachmentsDirectory()
        let destName = "\(Int(Date().timeIntervalSince1970 * 1000))_\(sourceURL.lastPathComponent)"
        let dest = dir.appendingPathComponent(destName)
        if FileManager.default.fileExists(atPath: dest.path) {
            try FileManager.default.removeItem(at: dest)
        }
        try FileManager.default.copyItem(at: sourceURL, to: dest)
        return await buildMetadata(for: dest)
    }

    static func buildMetadata(for localURL: URL) async -> LosslessAttachmentMeta {
        let fileName = localURL.lastPathComponent
        let utType = UTType(filenameExtension: localURL.pathExtension)
        let mimeType = utType?.preferredMIMEType ?? "application/octet-stream"
        let attrs = try? FileManager.default.attributesOfItem(atPath: localURL.path)
        let sizeBytes = (attrs?[.size] as? NSNumber)?.int64Value ?? 0

        if utType?.conforms(to: .movie) == true || mimeType.hasPrefix("video/") {
            let info = await inspectVideo(at: localURL)
            return LosslessAttachmentMeta(
                fileName: fileName,
                mimeType: mimeType,
                sizeBytes: sizeBytes,
                width: info.width,
                height: info.height,
                durationMs: info.durationMs,
                localFilePath: localURL.path,
                messageType: .VIDEO_4K
            )
        } else if utType?.conforms(to: .image) == true || mimeType.hasPrefix("image/") {
            return LosslessAttachmentMeta(
                fileName: fileName,
                mimeType: mimeType,
                sizeBytes: sizeBytes,
                width: nil,
                height: nil,
                durationMs: nil,
                localFilePath: localURL.path,
                messageType: .IMAGE
            )
        } else {
            return LosslessAttachmentMeta(
                fileName: fileName,
                mimeType: mimeType,
                sizeBytes: sizeBytes,
                width: nil,
                height: nil,
                durationMs: nil,
                localFilePath: localURL.path,
                messageType: .FILE
            )
        }
    }

    static func inspectVideo(at url: URL) async -> (width: Int64?, height: Int64?, durationMs: Int64?) {
        let asset = AVURLAsset(url: url)
        do {
            let duration = try await asset.load(.duration)
            let tracks = try await asset.loadTracks(withMediaType: .video)
            let durationMs = duration.seconds.isFinite ? Int64(duration.seconds * 1000) : nil
            if let track = tracks.first {
                let size = try await track.load(.naturalSize)
                let transform = try await track.load(.preferredTransform)
                let transformed = size.applying(transform)
                let w = Int64(abs(transformed.width))
                let h = Int64(abs(transformed.height))
                return (w > 0 ? w : nil, h > 0 ? h : nil, durationMs)
            }
            return (nil, nil, durationMs)
        } catch {
            return (nil, nil, nil)
        }
    }

    static func formatFileSize(_ bytes: Int64?) -> String {
        guard let bytes, bytes > 0 else { return "قەبارەی ڕەسەن" }
        let formatter = ByteCountFormatter()
        formatter.countStyle = .file
        return formatter.string(fromByteCount: bytes)
    }
}
