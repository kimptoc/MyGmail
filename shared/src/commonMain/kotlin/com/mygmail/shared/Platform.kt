package com.mygmail.shared

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform
