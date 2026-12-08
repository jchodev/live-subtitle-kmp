package com.jerry.live_subtitle_kmp

import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch

/** Runs the Swift `audio-helper` that scripts/run.sh puts next to the app's launcher (macOS). */
class HelperAudioCapture : AudioCapture {
    override fun capture(): Flow<CaptureEvent> = callbackFlow {
        val helper = ProcessHandle.current().info().command().orElse(null)
            ?.let { File(it).resolveSibling("audio-helper") }

        if (helper == null || !helper.canExecute()) {
            send(CaptureEvent.Failed("搵唔到 audio-helper。請用 scripts/run.sh 開 app，唔好喺 IDE 撳 Run。"))
            close()
            awaitClose()
            return@callbackFlow
        }

        val process = ProcessBuilder(helper.absolutePath).redirectErrorStream(true).start()
        launch(Dispatchers.IO) {
            var reportedError = false
            process.inputStream.bufferedReader().forEachLine { line ->
                parseHelperLine(line)?.let {
                    if (it is CaptureEvent.Failed) reportedError = true
                    trySend(it)
                }
            }
            val code = process.waitFor()
            if (code != 0 && !reportedError) trySend(CaptureEvent.Failed("audio-helper 停咗 (exit $code)"))
            close()
        }

        awaitClose {
            // Closing stdin tells the helper to release the tap and exit.
            runCatching { process.outputStream.close() }
            if (!process.waitFor(1, TimeUnit.SECONDS)) process.destroy()
        }
    }.buffer(Channel.UNLIMITED).flowOn(Dispatchers.IO) // never drop a finished sentence
}
