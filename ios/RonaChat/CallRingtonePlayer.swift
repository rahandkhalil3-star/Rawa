import Foundation
import AVFoundation
import AudioToolbox

@MainActor
final class CallRingtonePlayer: ObservableObject {
    @Published var isPlaying: Bool = false

    private var ringTask: Task<Void, Never>?
    private var audioPlayer: AVAudioPlayer?

    func startRinging(preset: RingtonePreset) {
        stopRinging()
        isPlaying = true

        configureAudioSession()

        ringTask = Task { [weak self] in
            guard let self else { return }
            while !Task.isCancelled {
                AudioServicesPlaySystemSound(kSystemSoundID_Vibrate)
                if preset == .SYSTEM_DEFAULT {
                    AudioServicesPlaySystemSound(1005)
                    try? await Task.sleep(nanoseconds: 1_400_000_000)
                } else {
                    self.playBuiltInOnce(preset: preset)
                    try? await Task.sleep(nanoseconds: 1_750_000_000)
                }
            }
        }
    }

    func preview(preset: RingtonePreset) {
        if isPlaying {
            stopRinging()
            return
        }
        isPlaying = true
        configureAudioSession()

        ringTask = Task { [weak self] in
            guard let self else { return }
            if preset == .SYSTEM_DEFAULT {
                AudioServicesPlaySystemSound(1005)
                try? await Task.sleep(nanoseconds: 1_500_000_000)
            } else {
                self.playBuiltInOnce(preset: preset)
                try? await Task.sleep(nanoseconds: 1_100_000_000)
                if !Task.isCancelled {
                    self.playBuiltInOnce(preset: preset)
                    try? await Task.sleep(nanoseconds: 1_000_000_000)
                }
            }
            self.stopRinging()
        }
    }

    func stopRinging() {
        ringTask?.cancel()
        ringTask = nil
        audioPlayer?.stop()
        audioPlayer = nil
        isPlaying = false
    }

    private func configureAudioSession() {
        let session = AVAudioSession.sharedInstance()
        // .ambient respects the iPhone hardware Silent switch automatically
        try? session.setCategory(.ambient, mode: .default, options: [.mixWithOthers])
        try? session.setActive(true)
    }

    private func playBuiltInOnce(preset: RingtonePreset) {
        let wavData = buildWavData(for: preset)
        do {
            let player = try AVAudioPlayer(data: wavData)
            player.volume = 1.0
            player.prepareToPlay()
            player.play()
            self.audioPlayer = player
        } catch {
            AudioServicesPlaySystemSound(1005)
        }
    }

    private func buildWavData(for preset: RingtonePreset) -> Data {
        let sampleRate = 22050
        let samples: [Int16]

        switch preset {
        case .RONA_MELODY:
            samples = buildMelodySamples(sampleRate: sampleRate, notesHz: [587.33, 739.99, 880.00, 1174.66], noteMs: 155, gapMs: 35)
        case .CRYSTAL_CHIME:
            samples = buildMelodySamples(sampleRate: sampleRate, notesHz: [659.25, 830.61, 987.77, 1318.51], noteMs: 130, gapMs: 25)
        case .CLASSIC_BELL, .SYSTEM_DEFAULT:
            samples = buildClassicBellSamples(sampleRate: sampleRate)
        }

        let numChannels: UInt16 = 1
        let bitsPerSample: UInt16 = 16
        let byteRate = UInt32(sampleRate) * UInt32(numChannels) * UInt32(bitsPerSample / 8)
        let blockAlign = numChannels * (bitsPerSample / 8)
        let dataSize = UInt32(samples.count * MemoryLayout<Int16>.size)
        let chunkSize = 36 + dataSize

        var data = Data()
        data.append("RIFF".data(using: .ascii)!)
        appendLE(&data, chunkSize)
        data.append("WAVE".data(using: .ascii)!)
        data.append("fmt ".data(using: .ascii)!)
        appendLE(&data, UInt32(16))
        appendLE(&data, UInt16(1))
        appendLE(&data, numChannels)
        appendLE(&data, UInt32(sampleRate))
        appendLE(&data, byteRate)
        appendLE(&data, blockAlign)
        appendLE(&data, bitsPerSample)
        data.append("data".data(using: .ascii)!)
        appendLE(&data, dataSize)

        for sample in samples {
            appendLE(&data, sample)
        }
        return data
    }

    private func appendLE<T: FixedWidthInteger>(_ data: inout Data, _ value: T) {
        var little = value.littleEndian
        withUnsafeBytes(of: &little) { ptr in
            data.append(contentsOf: ptr)
        }
    }

    private func buildMelodySamples(sampleRate: Int, notesHz: [Double], noteMs: Int, gapMs: Int) -> [Int16] {
        let noteSamples = (sampleRate * noteMs) / 1000
        let gapSamples = (sampleRate * gapMs) / 1000
        var out = [Int16](repeating: 0, count: notesHz.count * (noteSamples + gapSamples))

        var offset = 0
        for freq in notesHz {
            for i in 0..<noteSamples {
                let t = Double(i) / Double(sampleRate)
                let attack = min(1.0, Double(i) / (Double(sampleRate) * 0.015))
                let decay = exp(-4.2 * t)
                let fundamental = sin(2.0 * .pi * freq * t)
                let harmonic = 0.25 * sin(2.0 * .pi * (freq * 2.0) * t)
                let sample = (fundamental + harmonic) * attack * decay * 0.65
                let clamped = max(-1.0, min(1.0, sample))
                out[offset + i] = Int16(clamped * Double(Int16.max))
            }
            offset += noteSamples + gapSamples
        }
        return out
    }

    private func buildClassicBellSamples(sampleRate: Int) -> [Int16] {
        let ringSamples = (sampleRate * 420) / 1000
        let gapSamples = (sampleRate * 160) / 1000
        var out = [Int16](repeating: 0, count: ringSamples * 2 + gapSamples)

        func fillRing(start: Int) {
            for i in 0..<ringSamples {
                let t = Double(i) / Double(sampleRate)
                let modulation = 0.6 + 0.4 * sin(2.0 * .pi * 20.0 * t)
                let carrier = 0.55 * sin(2.0 * .pi * 880.0 * t) + 0.45 * sin(2.0 * .pi * 1108.73 * t)
                let attack = min(1.0, Double(i) / (Double(sampleRate) * 0.01))
                let release = min(1.0, Double(ringSamples - i) / (Double(sampleRate) * 0.03))
                let sample = carrier * modulation * attack * release * 0.6
                let clamped = max(-1.0, min(1.0, sample))
                out[start + i] = Int16(clamped * Double(Int16.max))
            }
        }

        fillRing(start: 0)
        fillRing(start: ringSamples + gapSamples)
        return out
    }
}
