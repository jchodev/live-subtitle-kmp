package com.jerry.live_subtitle_kmp

import java.io.File

/** A native helper that scripts/run.sh puts next to the app's launcher, or null when run from the IDE. */
fun bundledHelper(name: String): File? =
    ProcessHandle.current().info().command().orElse(null)
        ?.let { File(it).resolveSibling(name) }
        ?.takeIf { it.canExecute() }
