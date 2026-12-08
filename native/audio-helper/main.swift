// System audio capture + English speech recognition helper.
// Core Audio tap setup and SpeechAnalyzer usage adapted from Cicada (https://github.com/wquguru/cicada), Apache-2.0.
//
// stdout protocol, one line each:
//   status <message>     progress while starting
//   ready                listening
//   level <rms 0..1>     10 times a second
//   partial <text>       the sentence still being recognised (replaces the previous partial)
//   final <text>         a finished piece of text
//   error <message>
// The helper exits when its stdin closes, so it never outlives the app.

import AVFoundation
import AudioToolbox
import CoreAudio
import CoreMedia
import Foundation
import Speech

let outputLock = NSLock()

func emit(_ line: String) {
    outputLock.lock()
    defer { outputLock.unlock() }
    print(line)
    fflush(stdout)
}

func oneLine(_ text: String) -> String {
    text.replacingOccurrences(of: "\n", with: " ").trimmingCharacters(in: .whitespaces)
}

var tapID = AudioObjectID(kAudioObjectUnknown)
var aggregateID = AudioObjectID(kAudioObjectUnknown)
var procID: AudioDeviceIOProcID?
let audioQueue = DispatchQueue(label: "livesubtitle.audio", qos: .userInteractive)

// Shared between the audio queue, the results task and the timer; guard with `lock`.
let lock = NSLock()
var loudest: Float = 0
var hasPartial = false
var partialStarted = Date()
var partialChanged = Date()
var finalizing = false

var analyzer: SpeechAnalyzer?
var timer: DispatchSourceTimer?

func cleanup() {
    if aggregateID != kAudioObjectUnknown {
        if let procID {
            AudioDeviceStop(aggregateID, procID)
            AudioDeviceDestroyIOProcID(aggregateID, procID)
        }
        AudioHardwareDestroyAggregateDevice(aggregateID)
        aggregateID = AudioObjectID(kAudioObjectUnknown)
    }
    if tapID != kAudioObjectUnknown {
        AudioHardwareDestroyProcessTap(tapID)
        tapID = AudioObjectID(kAudioObjectUnknown)
    }
}

func fail(_ message: String) -> Never {
    emit("error \(oneLine(message))")
    cleanup()
    exit(1)
}

func check(_ status: OSStatus, _ what: String) {
    if status != noErr { fail("\(what) (\(status))") }
}

func address(_ selector: AudioObjectPropertySelector) -> AudioObjectPropertyAddress {
    AudioObjectPropertyAddress(mSelector: selector,
                               mScope: kAudioObjectPropertyScopeGlobal,
                               mElement: kAudioObjectPropertyElementMain)
}

func defaultOutputUID() -> String {
    var device = AudioObjectID(kAudioObjectUnknown)
    var size = UInt32(MemoryLayout<AudioObjectID>.size)
    var deviceAddress = address(kAudioHardwarePropertyDefaultOutputDevice)
    check(AudioObjectGetPropertyData(AudioObjectID(kAudioObjectSystemObject), &deviceAddress, 0, nil, &size, &device),
          "cannot find the default output device")

    var uid: Unmanaged<CFString>?
    var uidSize = UInt32(MemoryLayout<Unmanaged<CFString>?>.size)
    var uidAddress = address(kAudioDevicePropertyDeviceUID)
    check(AudioObjectGetPropertyData(device, &uidAddress, 0, nil, &uidSize, &uid), "cannot read the output device id")
    guard let uid else { fail("output device has no id") }
    return uid.takeRetainedValue() as String
}

func sampleRate(of device: AudioObjectID) -> Double {
    var rate: Float64 = 0
    var size = UInt32(MemoryLayout<Float64>.size)
    var rateAddress = address(kAudioDevicePropertyNominalSampleRate)
    check(AudioObjectGetPropertyData(device, &rateAddress, 0, nil, &size, &rate), "cannot read the sample rate")
    return rate
}

/// Taps everything the Mac plays and hands it to `send`, converted to `target`.
func startCapture(target: AVAudioFormat, send: @escaping (AVAudioPCMBuffer) -> Void) {
    // Creating the tap makes macOS ask for "System Audio Recording".
    let description = CATapDescription(stereoGlobalTapButExcludeProcesses: [])
    description.name = "LiveSubtitle"
    description.isPrivate = true
    check(AudioHardwareCreateProcessTap(description, &tapID), "cannot create the system audio tap")

    let outputUID = defaultOutputUID()
    let aggregate: [String: Any] = [
        kAudioAggregateDeviceNameKey: "LiveSubtitle Tap",
        kAudioAggregateDeviceUIDKey: "com.jerry.livesubtitle.\(UUID().uuidString)",
        kAudioAggregateDeviceMainSubDeviceKey: outputUID,
        kAudioAggregateDeviceIsPrivateKey: true,
        kAudioAggregateDeviceIsStackedKey: false,
        kAudioAggregateDeviceTapAutoStartKey: true,
        kAudioAggregateDeviceSubDeviceListKey: [[kAudioSubDeviceUIDKey: outputUID]],
        kAudioAggregateDeviceTapListKey: [[
            kAudioSubTapUIDKey: description.uuid.uuidString,
            kAudioSubTapDriftCompensationKey: true,
        ]],
    ]
    check(AudioHardwareCreateAggregateDevice(aggregate as CFDictionary, &aggregateID),
          "cannot create the capture device")

    guard let source = AVAudioFormat(commonFormat: .pcmFormatFloat32, sampleRate: sampleRate(of: aggregateID),
                                     channels: 1, interleaved: false),
          let converter = AVAudioConverter(from: source, to: target)
    else { fail("cannot convert the audio format") }
    converter.primeMethod = .none

    check(AudioDeviceCreateIOProcIDWithBlock(&procID, aggregateID, audioQueue) { _, input, _, _, _ in
        let list = UnsafeMutableAudioBufferListPointer(UnsafeMutablePointer(mutating: input))
        // The tap's stream comes after any input channels of the output device, so take the last one.
        guard list.count > 0 else { return }
        let buffer = list[list.count - 1]
        guard let data = buffer.mData else { return }
        let channels = max(1, Int(buffer.mNumberChannels))
        let frames = Int(buffer.mDataByteSize) / MemoryLayout<Float32>.size / channels
        guard frames > 0,
              let mono = AVAudioPCMBuffer(pcmFormat: source, frameCapacity: AVAudioFrameCount(frames)),
              let out = mono.floatChannelData
        else { return }
        mono.frameLength = AVAudioFrameCount(frames)

        let samples = data.assumingMemoryBound(to: Float32.self)
        var sum: Float = 0
        for frame in 0..<frames {
            var value: Float = 0
            for channel in 0..<channels { value += samples[frame * channels + channel] }
            value /= Float(channels)
            out[0][frame] = value
            sum += value * value
        }
        lock.lock()
        loudest = max(loudest, (sum / Float(frames)).squareRoot())
        lock.unlock()

        let capacity = AVAudioFrameCount(Double(frames) * target.sampleRate / source.sampleRate) + 32
        guard let converted = AVAudioPCMBuffer(pcmFormat: target, frameCapacity: capacity) else { return }
        var used = false
        var error: NSError?
        converter.convert(to: converted, error: &error) { _, status in
            if used {
                status.pointee = .noDataNow
                return nil
            }
            used = true
            status.pointee = .haveData
            return mono
        }
        if error == nil, converted.frameLength > 0 { send(converted) }
    }, "cannot read from the capture device")

    check(AudioDeviceStart(aggregateID, procID), "cannot start capturing")
}

/// Sends the level, and closes the sentence after a pause. A paused video sends no audio at all,
/// so without this the last sentence would stay unfinished.
func tick() {
    lock.lock()
    let level = loudest
    loudest = 0
    let now = Date()
    let pause = now.timeIntervalSince(partialStarted) >= 8 ? 0.6 : 1.2
    let shouldFinalize = hasPartial && !finalizing && now.timeIntervalSince(partialChanged) >= pause
    if shouldFinalize { finalizing = true }
    lock.unlock()

    emit(String(format: "level %.5f", level))

    if shouldFinalize, let analyzer {
        Task {
            try? await analyzer.finalize(through: nil)
            lock.lock()
            finalizing = false
            partialChanged = Date()
            lock.unlock()
        }
    }
}

func run() async throws {
    guard SpeechTranscriber.isAvailable else {
        fail("this Mac does not support Apple speech recognition (needs Apple silicon and macOS 26)")
    }
    let transcriber = SpeechTranscriber(locale: Locale(identifier: "en-US"),
                                        transcriptionOptions: [],
                                        reportingOptions: [.volatileResults, .fastResults],
                                        attributeOptions: [])

    if await AssetInventory.status(forModules: [transcriber]) == .unsupported {
        fail("English speech recognition is not supported on this Mac")
    }
    if let request = try await AssetInventory.assetInstallationRequest(supporting: [transcriber]) {
        emit("status downloading the English speech model")
        try await request.downloadAndInstall()
    }

    guard let format = await SpeechAnalyzer.bestAvailableAudioFormat(compatibleWith: [transcriber]) else {
        fail("no audio format for speech recognition")
    }
    let speech = SpeechAnalyzer(modules: [transcriber])
    try await speech.prepareToAnalyze(in: format)
    analyzer = speech
    let (stream, input) = AsyncStream.makeStream(of: AnalyzerInput.self, bufferingPolicy: .unbounded)

    Task {
        do {
            for try await result in transcriber.results {
                let text = oneLine(String(result.text.characters))
                lock.lock()
                if result.isFinal {
                    hasPartial = false
                } else if !text.isEmpty {
                    if !hasPartial { partialStarted = Date() }
                    hasPartial = true
                    partialChanged = Date()
                }
                lock.unlock()
                if !text.isEmpty { emit("\(result.isFinal ? "final" : "partial") \(text)") }
            }
        } catch {
            fail("speech recognition stopped: \(error.localizedDescription)")
        }
    }

    try await speech.start(inputSequence: stream)
    startCapture(target: format) { input.yield(AnalyzerInput(buffer: $0)) }
    emit("ready")

    let source = DispatchSource.makeTimerSource(queue: .main)
    source.schedule(deadline: .now() + 0.1, repeating: 0.1)
    source.setEventHandler { tick() }
    source.resume()
    timer = source
}

DispatchQueue.global().async {
    while readLine() != nil {}
    cleanup()
    exit(0)
}

Task {
    do {
        try await run()
    } catch {
        fail(error.localizedDescription)
    }
}

dispatchMain()
