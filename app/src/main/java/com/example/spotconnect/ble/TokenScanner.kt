package com.example.spotconnect.ble

import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanRecord
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context

/** Looks for other phones' tokens and reports every one that arrives. */
interface TokenScanner {
    /** Starts scanning; [onToken] is called with the raw advertisement bytes of every sighting. */
    fun start(onToken: (ByteArray) -> Unit)

    fun stop()

    val isRunning: Boolean
}

/**
 * Scans for SpotConnect advertisements.
 *
 * The service UUID filter runs in the controller, so this costs far less than an unfiltered scan:
 * discovery runs the whole time somebody is signed in, including with the screen off.
 *
 * @param scanMode one of the [ScanSettings.SCAN_MODE_*] constants.
 */
class BleTokenScanner(
    context: Context,
    private val scanMode: Int = ScanSettings.SCAN_MODE_LOW_POWER,
    private val log: (String) -> Unit = {},
) : TokenScanner {
    private val adapter =
        (context.applicationContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

    private var callback: ScanCallback? = null

    override var isRunning: Boolean = false
        private set

    override fun start(onToken: (ByteArray) -> Unit) {
        stop()

        val bluetoothAdapter = adapter
        if (bluetoothAdapter == null) {
            log("this device has no Bluetooth adapter")
            return
        }
        if (!runCatching { bluetoothAdapter.isEnabled }.getOrDefault(false)) {
            log("Bluetooth is off")
            return
        }
        val scanner =
            runCatching { bluetoothAdapter.bluetoothLeScanner }.getOrNull()
                ?: return log("this device cannot scan for Bluetooth LE devices")

        val settings =
            ScanSettings
                .Builder()
                .setScanMode(scanMode)
                .setReportDelay(0L)
                .setCallbackType(ScanSettings.CALLBACK_TYPE_ALL_MATCHES)
                .build()
        val filters = listOf(ScanFilter.Builder().setServiceUuid(SpotAdvertisements.SERVICE_PARCEL_UUID).build())

        val scanCallback =
            object : ScanCallback() {
                override fun onScanResult(
                    callbackType: Int,
                    result: ScanResult,
                ) {
                    handle(result.scanRecord, onToken)
                }

                override fun onBatchScanResults(results: MutableList<ScanResult>) {
                    results.forEach { result -> handle(result.scanRecord, onToken) }
                }

                override fun onScanFailed(errorCode: Int) {
                    isRunning = false
                    log("scanning failed with code $errorCode")
                }
            }

        callback = scanCallback
        try {
            scanner.startScan(filters, settings, scanCallback)
            isRunning = true
        } catch (e: SecurityException) {
            callback = null
            log("scanning needs the Bluetooth scan permission")
        }
    }

    override fun stop() {
        val current = callback ?: return
        callback = null
        isRunning = false
        try {
            adapter?.bluetoothLeScanner?.stopScan(current)
        } catch (e: SecurityException) {
            // The permission was revoked after scanning started, so there is nothing to stop.
            log("stopping a scan needs the Bluetooth scan permission")
        }
    }

    /** The advertisement and the scan response are merged, so the token is found in either. */
    private fun handle(
        record: ScanRecord?,
        onToken: (ByteArray) -> Unit,
    ) {
        if (record == null) return
        val token =
            record.getManufacturerSpecificData(SpotAdvertisements.COMPANY_ID)
                ?: record.getServiceData(SpotAdvertisements.SERVICE_PARCEL_UUID)
                ?: return
        onToken(token)
    }
}
