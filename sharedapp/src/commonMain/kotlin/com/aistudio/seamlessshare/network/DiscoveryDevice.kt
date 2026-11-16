package com.aistudio.seamlessshare.network

data class DiscoveryDevice(
    val name: String,
    val ip: String,
    val port: Int = 8282,
    val lastSeen: Long = 0,
    val isKnown: Boolean = false
)
