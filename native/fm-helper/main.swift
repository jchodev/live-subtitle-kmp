// Translation with Apple's on-device Foundation Model (needs Apple Intelligence).
//
//   fm-helper --check   prints "available" or "unavailable <reason>"
//   fm-helper           reads one JSON request per line: {"instructions": "...", "text": "..."}
//                       and answers each with one line:  {"content": "..."} or {"error": "..."}
// It exits when its stdin closes.

import Foundation
import FoundationModels

let model = SystemLanguageModel(useCase: .general, guardrails: .permissiveContentTransformations)

func unavailableReason() -> String? {
    switch model.availability {
    case .available:
        return nil
    case .unavailable(.deviceNotEligible):
        return "this Mac does not support Apple Intelligence"
    case .unavailable(.appleIntelligenceNotEnabled):
        return "Apple Intelligence is turned off in System Settings"
    case .unavailable(.modelNotReady):
        return "the Apple model is still downloading"
    case .unavailable:
        return "the Apple model is not available"
    }
}

func reply(_ object: [String: String]) {
    let data = (try? JSONSerialization.data(withJSONObject: object)) ?? Data("{\"error\":\"encoding failed\"}".utf8)
    print(String(decoding: data, as: UTF8.self))
    fflush(stdout)
}

if CommandLine.arguments.contains("--check") {
    if let reason = unavailableReason() {
        print("unavailable \(reason)")
    } else {
        print("available")
    }
    exit(0)
}

Task {
    while let line = readLine() {
        guard let request = try? JSONSerialization.jsonObject(with: Data(line.utf8)) as? [String: String],
              let instructions = request["instructions"], let text = request["text"]
        else {
            reply(["error": "bad request"])
            continue
        }
        do {
            // A new session each time, so earlier sentences never fill up the context.
            let session = LanguageModelSession(model: model, instructions: instructions)
            let response = try await session.respond(to: text, options: GenerationOptions(sampling: .greedy))
            reply(["content": response.content])
        } catch {
            reply(["error": error.localizedDescription])
        }
    }
    exit(0)
}

dispatchMain()
