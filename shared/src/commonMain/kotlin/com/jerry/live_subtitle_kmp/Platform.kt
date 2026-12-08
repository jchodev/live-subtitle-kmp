package com.jerry.live_subtitle_kmp

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform
