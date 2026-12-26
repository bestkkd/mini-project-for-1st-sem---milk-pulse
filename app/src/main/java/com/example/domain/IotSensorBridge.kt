package com.example.domain

/**
 * Integration-ready hardware abstraction for future IoT dairy analyzers:
 * - Ultrasonic Lactoscan / Fat & SNF milk analyzers (BLE / USB-Serial)
 * - Chilling tank temperature probes (MQTT / BLE GATT)
 * - Digital milk flow meters (Modbus / BLE)
 *
 * Notice: No simulated/random telemetry values are injected into real production records.
 * Operators record genuine field measurements until a physical sensor adapter is paired.
 */
data class IotTelemetryPacket(
    val deviceId: String,
    val flowLiters: Double?,
    val temperatureC: Double?,
    val fatPercent: Double?,
    val snfPercent: Double?,
    val density: Double?,
    val phLevel: Double?,
    val capturedAtMillis: Long
)

sealed interface IotConnectionState {
    data object Disconnected : IotConnectionState
    data class Paired(val deviceName: String, val protocol: String) : IotConnectionState
    data class Error(val reason: String) : IotConnectionState
}

interface IotSensorAdapter {
    val adapterName: String
    val supportedProtocols: List<String>
    fun getConnectionState(): IotConnectionState
}

class DefaultIotSensorBridge : IotSensorAdapter {
    override val adapterName: String = "DairyLink BLE/USB Bridge"
    override val supportedProtocols: List<String> = listOf("BLE GATT 0x181A", "USB-CDC Lactoscan", "MQTT Chiller")
    override fun getConnectionState(): IotConnectionState = IotConnectionState.Disconnected
}
