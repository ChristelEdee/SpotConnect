package com.example.spotconnect.provider

import com.example.spotconnect.alerts.EncounterAlerts
import com.example.spotconnect.ble.BleDiscovery
import com.example.spotconnect.data.local.BlockRepository
import com.example.spotconnect.data.local.BluetoothTokenRepository
import com.example.spotconnect.data.local.CacheMirror
import com.example.spotconnect.data.local.DailyActivityRepository
import com.example.spotconnect.data.local.EncounterRepository
import com.example.spotconnect.data.local.FriendshipRepository
import com.example.spotconnect.data.local.MetSpotRepository
import com.example.spotconnect.data.local.NotificationRepository
import com.example.spotconnect.data.local.SharedDailyActivityRepository
import com.example.spotconnect.data.local.UserRepository
import com.example.spotconnect.data.remote.ReportRemoteSource
import com.example.spotconnect.data.remote.UserRemoteSource
import com.example.spotconnect.data.session.SessionProvider
import com.example.spotconnect.data.sync.DataSyncer
import com.example.spotconnect.location.SpotLocator

/**
 * The app-wide objects a screen may ask for.
 *
 * Everything here is created once per process by [com.example.spotconnect.SpotConnectApp]; a screen
 * only ever reads them. Publishing them through an interface rather than through the `Application`
 * class keeps the UI free of casts and lets a screen be driven by a test double, which is not
 * possible when the only way to get a repository is to downcast a `Context`.
 *
 * Screens get these through [LocalAppServices], not by reaching for the application themselves.
 */
interface AppServices {
    /** Who is signed in, and the flow that says when that changes. */
    val session: SessionProvider

    /** The signed-in user's profile, and username claims. */
    val users: UserRepository

    /** Reads users from Firestore to refill the cache on demand, as the profile's Retry does. */
    val remoteUsers: UserRemoteSource

    /** Writes fetched documents straight into Room, so a refresh is visible to every screen. */
    val cache: CacheMirror

    /** The meetings in the user's History. */
    val encounters: EncounterRepository

    /**
     * Where the user met somebody. Kept on this phone only: it has no remote source, never joins the
     * sync queue, and is what the Home map draws its pins from.
     */
    val metSpots: MetSpotRepository

    /**
     * The phone's own fix. It pins a meeting when an encounter is saved, and centres the Home map on
     * the user; nothing it returns is ever uploaded.
     */
    val spotLocator: SpotLocator

    /** The daily steps, active minutes, and people met. */
    val dailyActivity: DailyActivityRepository

    /** Viewer-scoped daily summaries, published by owners and downloaded for accepted friends. */
    val sharedActivity: SharedDailyActivityRepository

    /** Friend requests, accepted friends, and who may not be seen. */
    val friendships: FriendshipRepository

    /** Blocks, in both directions. */
    val blocks: BlockRepository

    /** Files reports straight to Firestore; they are never read back on the phone. */
    val reports: ReportRemoteSource

    /** The Bluetooth tokens the user publishes so nearby phones can resolve them. */
    val tokens: BluetoothTokenRepository

    /** The sync that fills the Room cache from the cloud and drains queued writes. */
    val sync: DataSyncer

    /** Nearby discovery, restarted when the signed-in user grants a permission by hand. */
    val discovery: BleDiscovery

    /** The newest person met, and the profile the encounter notification asked to open. */
    val encounterAlerts: EncounterAlerts

    /** People met and new friends for the notifications panel. */
    val notifications: NotificationRepository
}
