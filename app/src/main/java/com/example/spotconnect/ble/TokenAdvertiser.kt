package com.example.spotconnect.ble

import android.bluetooth.BluetoothManager
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.content.Context

/** Broadcasts this phone's token so nearby phones can resolve it to its user. */
interface TokenAdvertiser {
    /** Replaces whatever is being advertised with [token]. Safe to call when already running. */
    fun start(token: ByteArray)

    fun stop()

    val isRunning: Boolean
}

/**
 * The measured-working transport: the service UUID in the advertisement itself, so scanners can
 * filter in the controller, and the token in the scan response, where the full 16 bytes fit.
 *
 * Extended advertising was measured on the same phone and needs a non-connectable, non-scannable
 * set with dBm transmit power; it is not used here because the token already fits the legacy
 * budget and the legacy path is the one that behaved consistently.
 *
 * @param advertiseMode one of [AdvertiseSettings.ADVERTISE_MODE_LOW_POWER],
 *   [AdvertiseSettings.ADVERTISE_MODE_BALANCED] or [AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY].
 * @param txPowerLevel one of the [AdvertiseSettings.ADVERTISE_TX_POWER_*] constants.
 */
class BleTokenAdvertiser(
    context: Context,
    private val advertiseMode: Int = AdvertiseSettings.ADVERTISE_MODE_BALANCED,
    private val txPowerLevel: Int = AdvertiseSettings.ADVERTISE_TX_POWER_MEDIUM,
    private val log: (String) -> Unit = {},
) : TokenAdvertiser {
    private val adapter =
        (context.applicationContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

    private var callback: AdvertiseCallback? = null

    override var isRunning: Boolean = false
        private set

    override fun start(token: ByteArray) {
        stop()

        if (!SpotAdvertisements.fitsScanResponse(token.size)) {
            log("a ${token.size} B token does not fit a ${SpotAdvertisements.LEGACY_AD_BYTES} B scan response")
            return
        }
        val bluetoothAdapter = adapter
        if (bluetoothAdapter == null) {
            log("this device has no Bluetooth adapter")
            return
        }
        if (!runCatching { bluetoothAdapter.isEnabled }.getOrDefault(false)) {
            log("Bluetooth is off")
            return
        }
        val advertiser =
            runCatching { bluetoothAdapter.bluetoothLeAdvertiser }.getOrNull()
                ?: return log("this device does not support advertising")

        val settings =
            AdvertiseSettings
                .Builder()
                .setAdvertiseMode(advertiseMode)
                .setTxPowerLevel(txPowerLevel)
                // A scan response is only transmitted for connectable advertising, so this has to
                // stay true even though nobody connects.
                .setConnectable(true)
                .setTimeout(0)
                .build()

        val advertiseData = payload().addServiceUuid(SpotAdvertisements.SERVICE_PARCEL_UUID).build()
        val scanResponse = payload().addManufacturerData(SpotAdvertisements.COMPANY_ID, token).build()

        val advertiseCallback =
            object : AdvertiseCallback() {
                override fun onStartSuccess(settingsInEffect: AdvertiseSettings) {
                    isRunning = true
                }

                override fun onStartFailure(errorCode: Int) {
                    isRunning = false
                    log("advertising failed with code $errorCode")
                }
            }

        callback = advertiseCallback
        try {
            advertiser.startAdvertising(settings, advertiseData, scanResponse, advertiseCallback)
        } catch (e: SecurityException) {
            callback = null
            log("advertising needs the Bluetooth advertise permission")
        } catch (e: IllegalArgumentException) {
            callback = null
            log("the advertisement was rejected: ${e.message}")
        }
    }

    override fun stop() {
        val current = callback ?: return
        callback = null
        isRunning = false
        try {
            adapter?.bluetoothLeAdvertiser?.stopAdvertising(current)
        } catch (e: SecurityException) {
            // The permission was revoked after advertising started, so there is nothing to stop.
            log("stopping advertising needs the Bluetooth advertise permission")
        }
    }

    private fun payload(): AdvertiseData.Builder =
        AdvertiseData
            .Builder()
            .setIncludeDeviceName(false)
            .setIncludeTxPowerLevel(false)
}
