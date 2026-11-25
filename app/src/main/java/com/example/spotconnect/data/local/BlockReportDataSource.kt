package com.example.spotconnect.data.local

import com.example.spotconnect.data.remote.Report
import com.example.spotconnect.data.remote.ReportReason
import com.example.spotconnect.data.remote.ReportRemoteSource
import com.example.spotconnect.data.remote.ReportResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

/**
 * Someone the signed-in user blocked, as the blocked users list shows them.
 *
 * @property displayName the cached name, or null when their profile isn't on this phone.
 * @property username the cached username, or null for the same reason.
 */
data class BlockedUser(
    val userId: String,
    val displayName: String?,
    val username: String?,
)

/**
 * Blocking, unblocking and reporting, for the screens that offer them.
 *
 * The screens depend on this rather than on the repositories, so the ViewModel behind them can be
 * driven by a test double.
 */
interface BlockReportDataSource {
    /** The users [ownerId] blocked, with whatever profile details are cached. */
    fun watchBlockedUsers(ownerId: String): Flow<List<BlockedUser>>

    suspend fun block(
        ownerId: String,
        otherId: String,
    ): BlockResult

    suspend fun unblock(
        ownerId: String,
        otherId: String,
    )

    suspend fun report(
        ownerId: String,
        otherId: String,
        reason: ReportReason,
    ): ReportResult
}

/**
 * [BlockReportDataSource] over the shared repositories.
 *
 * Blocks go through [BlockRepository], so they are saved in Room first and reach Firestore through
 * the sync queue; the History and Home lists drop the person as soon as the Room row exists.
 */
class RoomBlockReportDataSource(
    private val blocks: BlockRepository,
    private val users: UserRepository,
    private val reports: ReportRemoteSource,
    private val clock: () -> Long = System::currentTimeMillis,
) : BlockReportDataSource {
    @OptIn(ExperimentalCoroutinesApi::class)
    override fun watchBlockedUsers(ownerId: String): Flow<List<BlockedUser>> =
        blocks.watchBlockedUserIds(ownerId).flatMapLatest { ids ->
            users.watchUsers(ids).map { profiles ->
                val byId = profiles.associateBy { it.userId }
                ids.map { id -> BlockedUser(id, byId[id]?.displayName, byId[id]?.username) }
            }
        }

    override suspend fun block(
        ownerId: String,
        otherId: String,
    ) = blocks.blockUser(ownerId, otherId, clock())

    override suspend fun unblock(
        ownerId: String,
        otherId: String,
    ) = blocks.unblockUser(ownerId, otherId)

    override suspend fun report(
        ownerId: String,
        otherId: String,
        reason: ReportReason,
    ) = reports.report(Report(reporterId = ownerId, reportedId = otherId, reason = reason, createdAt = clock()))
}
