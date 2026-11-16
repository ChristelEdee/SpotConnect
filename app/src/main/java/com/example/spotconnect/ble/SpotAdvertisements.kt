package com.example.spotconnect.ble

import android.os.ParcelUuid
import java.util.UUID
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * The advertisement format two SpotConnect phones use to recognise each other.
 *
 * The token is the only thing that crosses the radio. No user id, name or profile field is ever
 * transmitted: a phone broadcasts a rotating token, and the phone that receives it asks the cloud
 * which user that token belongs to.
 *
 * A 16-byte token does not fit in one legacy advertisement next to the service UUID
 * (31 bytes = 3 flags + 18 UUID + 4 manufacturer overhead + 6 token bytes), so the UUID rides the
 * advertisement and the token rides the 31-byte scan response, which was measured working on a
 * SM-G781W running Android 13.
 */
@OptIn(ExperimentalEncodingApi::class)
object SpotAdvertisements {
    /** Custom 128-bit service UUID that every SpotConnect advertisement carries. */
    val SERVICE_UUID: UUID = UUID.fromString("6f1b6a3c-2f4e-4b8a-9d51-7c4d2a5e8b10")
    val SERVICE_PARCEL_UUID: ParcelUuid = ParcelUuid(SERVICE_UUID)

    /** 0xFFFF is reserved for testing; a published app needs a Bluetooth SIG company identifier. */
    const val COMPANY_ID = 0xFFFF

    /** The only token size discovery accepts, matching [com.example.spotconnect.data.local.BluetoothToken]. */
    const val TOKEN_BYTES = 16

    // Legacy advertising budget, from AOSP BluetoothLeAdvertiser.MAX_ADVERTISING_DATA_BYTES.
    const val LEGACY_AD_BYTES = 31
    const val FLAGS_BYTES = 3
    const val UUID_128_BYTES = 18
    const val MANUFACTURER_OVERHEAD_BYTES = 4

    /** What is left for a token in a 31-byte scan response: 27 bytes, so 16 fits. */
    const val SCAN_RESPONSE_TOKEN_BYTES = LEGACY_AD_BYTES - MANUFACTURER_OVERHEAD_BYTES

    // URL-safe and unpadded, exactly as BluetoothTokenRepository.newToken() writes it, so a token
    // seen over the air produces the same string that is stored in Room and Firestore.
    private val BASE64 = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT_OPTIONAL)

    /** Advertisement bytes -> the string key stored in Room and Firestore. */
    fun encode(bytes: ByteArray): String = BASE64.encode(bytes)

    /** A stored token -> the bytes actually advertised, or null when it is not valid Base64url. */
    fun decode(token: String): ByteArray? = runCatching { BASE64.decode(token) }.getOrNull()

    /** Whether a token of [bytes] fits the scan response it is advertised in. */
    fun fitsScanResponse(bytes: Int): Boolean = bytes <= SCAN_RESPONSE_TOKEN_BYTES
}
