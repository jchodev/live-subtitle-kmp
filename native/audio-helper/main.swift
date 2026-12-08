// System audio capture helper (step 1: volume level only).
// Core Audio process tap setup adapted from Cicada (https://github.com/wquguru/cicada), Apache-2.0.
//
// stdout protocol, one line each:
//   ready
//   level <rms 0..1> <audio buffers since last line>
//   error <message>
// The helper exits when its stdin closes, so it never outlives the app.

import AudioToolbox
import CoreAudio
import Foundation

func emit(_ line: String) {
    print(line)
    fflush(stdout)
}

var tapID = AudioObjectID(kAudioObjectUnknown)
var aggregateID = AudioObjectID(kAudioObjectUnknown)
var procID: AudioDeviceIOProcID?

let lock = NSLock()
var loudest: Float = 0
var bufferCount = 0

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
    emit("error \(message)")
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

func start() {
    // Tap everything the Mac plays. Creating it makes macOS ask for "System Audio Recording".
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

    check(AudioDeviceCreateIOProcIDWithBlock(&procID, aggregateID, nil) { _, input, _, _, _ in
        let list = UnsafeMutableAudioBufferListPointer(UnsafeMutablePointer(mutating: input))
        // The tap's stream comes after any input channels of the output device, so take the last one.
        guard list.count > 0 else { return }
        let buffer = list[list.count - 1]
        guard let data = buffer.mData else { return }
        let samples = data.assumingMemoryBound(to: Float32.self)
        let count = Int(buffer.mDataByteSize) / MemoryLayout<Float32>.size
        guard count > 0 else { return }
        var sum: Float = 0
        for i in 0..<count { sum += samples[i] * samples[i] }
        let rms = (sum / Float(count)).squareRoot()
        lock.lock()
        loudest = max(loudest, rms)
        bufferCount += 1
        lock.unlock()
    }, "cannot read from the capture device")

    check(AudioDeviceStart(aggregateID, procID), "cannot start capturing")
}

start()
emit("ready")

let timer = DispatchSource.makeTimerSource(queue: .main)
timer.schedule(deadline: .now() + 0.1, repeating: 0.1)
timer.setEventHandler {
    lock.lock()
    let level = loudest
    let count = bufferCount
    loudest = 0
    bufferCount = 0
    lock.unlock()
    emit(String(format: "level %.5f %d", level, count))
}
timer.resume()

DispatchQueue.global().async {
    while readLine() != nil {}
    DispatchQueue.main.async {
        cleanup()
        exit(0)
    }
}

dispatchMain()
