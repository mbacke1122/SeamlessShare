package com.aistudio.seamlessshare.network

data class DiscoveryDevice(
    val name: String,
    val ip: String,
    val port: Int = 8282,
    val lastSeen: Long = 0,
    val isKnown: Boolean = false,
    /** "android" ou "desktop", annoncé par l'appareil lors de la découverte ; null si inconnu. */
    val platform: String? = null
)
