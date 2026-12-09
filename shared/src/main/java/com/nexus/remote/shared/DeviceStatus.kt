package com.nexus.remote.shared

data class DeviceStatus(
    val deviceName: String,
    val androidVersion: String,
    val batteryPercent: Int,
    val isCharging: Boolean,
    val isOnline: Boolean
)
