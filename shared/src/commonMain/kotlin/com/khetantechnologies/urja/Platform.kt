package com.khetantechnologies.urja

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform