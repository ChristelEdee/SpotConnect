package com.example.spotconnect.data.local

import com.example.spotconnect.data.sync.socialActivityWindow
import com.example.spotconnect.provider.AppServices
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onStart
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** Cache reads needed by Social; tests supply flows without a database or Firebase. */
interface SocialActivityReader {
    fun watchFriends(owner: String): Flow<Set<String>>

    fun watchProfiles(ids: List<String>): Flow<List<User>>

    fun watchShared(
        owner: String,
        friends: List<String>,
        start: String,
        end: String,
    ): Flow<List<CachedSharedDailyActivity>>

    fun watchOwn(
        owner: String,
        start: String,
        end: String,
    ): Flow<List<DailyActivity>>
}

class RoomSocialActivityReader(
    private val services: AppServices,
) : SocialActivityReader {
    override fun watchFriends(owner: String) = services.sharedActivity.watchFriends(owner)

    override fun watchProfiles(ids: List<String>) = services.users.watchUsers(ids)

    override fun watchShared(
        owner: String,
        friends: List<String>,
        start: String,
        end: String,
    ) = services.sharedActivity.watchBetween(owner, friends, start, end)

    override fun watchOwn(
        owner: String,
        start: String,
        end: String,
    ) = services.dailyActivity.watchActivityBetween(owner, start, end)
}

/** Real standings and daily progress snapshots, read only from the viewer's Room cache. */
@OptIn(ExperimentalCoroutinesApi::class)
class RoomSocialDataSource(
    private val reader: SocialActivityReader,
    private val dates: () -> Flow<Calendar> = ::socialDates,
    private val worker: CoroutineDispatcher = Dispatchers.Default,
) : SocialDataSource {
    constructor(services: AppServices) : this(RoomSocialActivityReader(services))

    override fun watchStandings(
        userId: String,
        period: StandingsPeriod,
    ): Flow<List<StandingSummary>> =
        dates()
            .distinctUntilChanged { a, b -> socialDate(a) == socialDate(b) }
            .flatMapLatest { now ->
                val range = socialPeriodRange(period, now)
                reader.watchFriends(userId).distinctUntilChanged().flatMapLatest { ids ->
                    val friends = ids - userId
                    combine(
                        reader.watchProfiles((friends + userId).toList()),
                        reader.watchShared(userId, friends.toList(), range.first, range.second),
                        reader.watchOwn(userId, range.first, range.second),
                    ) { profiles, shared, own -> realStandings(userId, friends, profiles, shared, own) }
                        .onStart { emit(realStandings(userId, friends, emptyList(), emptyList(), emptyList())) }
                }
            }.flowOn(worker)

    override fun watchFriendUpdates(userId: String): Flow<List<FriendUpdateSummary>> =
        dates()
            .distinctUntilChanged { a, b -> socialDate(a) == socialDate(b) }
            .flatMapLatest { now ->
                val range = socialActivityWindow(now)
                reader.watchFriends(userId).distinctUntilChanged().flatMapLatest { ids ->
                    val friends = ids - userId
                    combine(
                        reader.watchProfiles(friends.toList()),
                        reader.watchShared(userId, friends.toList(), range.start, range.end),
                    ) { profiles, days -> realFriendUpdates(userId, friends, profiles, days) }
                        .onStart { emit(emptyList()) }
                }
            }.flowOn(worker)
}

/** Monday-based weeks and calendar months, using the viewing phone's local dates. */
internal fun socialPeriodRange(
    period: StandingsPeriod,
    now: Calendar,
): Pair<String, String> {
    val start =
        (now.clone() as Calendar).apply {
            when (period) {
                StandingsPeriod.TODAY -> Unit
                StandingsPeriod.THIS_WEEK -> add(Calendar.DAY_OF_YEAR, -((get(Calendar.DAY_OF_WEEK) + 5) % 7))
                StandingsPeriod.THIS_MONTH -> set(Calendar.DAY_OF_MONTH, 1)
            }
        }
    return socialDate(start) to socialDate(now)
}

internal fun realStandings(
    owner: String,
    friends: Set<String>,
    profiles: List<User>,
    shared: List<CachedSharedDailyActivity>,
    own: List<DailyActivity>,
): List<StandingSummary> {
    val names = profiles.associate { it.userId to it.displayName }

    fun total(values: List<Int>) = values.sumOf { it.toLong() }.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    return listOf(StandingSummary(owner, names[owner], total(own.filter { it.userId == owner }.map { it.steps }), true)) +
        (friends - owner).sorted().map { id ->
            val days = shared.filter { it.viewerId == owner && it.userId == id }
            StandingSummary(id, names[id], total(days.map { it.steps }), false, hasActivity = days.isNotEmpty())
        }
}

/** One stable daily walking/goal snapshot per friend, not a log of every sensor update. */
internal fun realFriendUpdates(
    owner: String,
    friends: Set<String>,
    profiles: List<User>,
    shared: List<CachedSharedDailyActivity>,
): List<FriendUpdateSummary> {
    val names = profiles.associate { it.userId to it.displayName }
    val format = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
    return shared
        .filter { it.viewerId == owner && it.userId in friends && it.userId != owner }
        .flatMap { day ->
            val time = runCatching { format.parse(day.date)?.time }.getOrNull() ?: return@flatMap emptyList()
            buildList {
                if (day.steps > 0) {
                    add(
                        FriendUpdateSummary(
                            "${day.userId}:${day.date}:steps",
                            names[day.userId],
                            FriendUpdateKind.WALKED_STEPS,
                            day.steps,
                            time,
                        ),
                    )
                }
                if (day.stepGoal > 0 &&
                    day.steps >= day.stepGoal
                ) {
                    add(
                        FriendUpdateSummary(
                            "${day.userId}:${day.date}:goal",
                            names[day.userId],
                            FriendUpdateKind.REACHED_STEP_GOAL,
                            day.stepGoal,
                            time,
                        ),
                    )
                }
            }
        }.sortedByDescending { it.time }
}

private fun socialDate(now: Calendar): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = now.timeZone }.format(now.time)

private fun socialDates(): Flow<Calendar> =
    flow {
        while (true) {
            emit(Calendar.getInstance())
            delay(60_000)
        }
    }
