package com.example.spotconnect.ui.profile

import androidx.lifecycle.ViewModelStore
import com.example.spotconnect.data.local.ProfileDataSource
import com.example.spotconnect.data.local.User
import com.example.spotconnect.data.local.profilePhotoUrlError
import com.example.spotconnect.data.session.SessionProvider
import com.example.spotconnect.ui.viewmodels.BIO_LIMIT
import com.example.spotconnect.ui.viewmodels.DISPLAY_NAME_LIMIT
import com.example.spotconnect.ui.viewmodels.ProfileViewModel
import com.example.spotconnect.ui.viewmodels.bioError
import com.example.spotconnect.ui.viewmodels.dailyStepGoalError
import com.example.spotconnect.ui.viewmodels.displayNameError
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = ViewModelStore()
    private val session = FakeSession()
    private val source = FakeSource()
    private val dates = MutableStateFlow("2026-12-02")

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun cleanup() {
        store.clear()
        Dispatchers.resetMain()
    }

    private fun viewModel() = ProfileViewModel(source, session, dates = { dates }).also { store.put("profile", it) }

    @Test
    fun limitsAllowBoundaryAndRejectOverflow() {
        assertNull(displayNameError("A".repeat(DISPLAY_NAME_LIMIT)))
        assertNotNull(displayNameError("A".repeat(DISPLAY_NAME_LIMIT + 1)))
        assertNotNull(displayNameError("  "))
        assertNull(bioError(""))
        assertNull(bioError("A".repeat(BIO_LIMIT)))
        assertNotNull(bioError("A".repeat(BIO_LIMIT + 1)))
    }

    @Test
    fun progressFollowsStepsAndSavedGoal() =
        runTest(dispatcher) {
            val vm = viewModel()
            advanceUntilIdle()
            assertEquals(8150, vm.uiState.todaySteps)
            source.steps.value = 9000
            advanceUntilIdle()
            assertEquals(9000, vm.uiState.todaySteps)
            vm.editProfile()
            vm.setDailyStepGoal("15000")
            vm.saveProfile()
            advanceUntilIdle()
            assertEquals(15000, vm.uiState.profile.dailyStepGoal)
            assertEquals(9000, vm.uiState.todaySteps)
        }

    @Test
    fun progressChangesDayAndStopsObservingOnSignOut() =
        runTest(dispatcher) {
            val vm = viewModel()
            advanceUntilIdle()
            source.steps.value = 0
            dates.value = "2026-12-03"
            advanceUntilIdle()
            assertEquals(listOf("2026-12-02", "2026-12-03"), source.stepDates)
            assertEquals(0, vm.uiState.todaySteps)
            session.ids.value = null
            advanceUntilIdle()
            source.steps.value = 500
            advanceUntilIdle()
            assertNull(vm.uiState.todaySteps)
            assertEquals(0, source.steps.subscriptionCount.value)
        }

    @Test
    fun stepGoalValidationRejectsInvalidNumbersAndAllowsBoundaries() {
        listOf("1000", "50000", "5500", "10000").forEach { assertNull(dailyStepGoalError(it)) }
        listOf("", "999", "50500", "1250", "-1000", "1.5", "abc", "999999999999", "+1000").forEach {
            assertNotNull("Expected an error for $it", dailyStepGoalError(it))
        }
    }

    @Test
    fun goalChangesSaveAndAreLoadedByANewViewModel() =
        runTest(dispatcher) {
            val vm = viewModel()
            advanceUntilIdle()
            vm.editProfile()
            assertEquals("12000", vm.uiState.goalInput)
            vm.setDailyStepGoal("15500")
            vm.saveProfile()
            advanceUntilIdle()
            assertEquals(15500, source.user.value?.dailyStepGoal)
            assertEquals(15500, vm.uiState.profile.dailyStepGoal)
            val reopened = viewModel()
            advanceUntilIdle()
            assertEquals(15500, reopened.uiState.profile.dailyStepGoal)
        }

    @Test
    fun invalidGoalKeepsDraftAndCancelDiscardsGoalEdits() =
        runTest(dispatcher) {
            val vm = viewModel()
            advanceUntilIdle()
            vm.editProfile()
            vm.setDailyStepGoal("1234")
            vm.saveProfile()
            advanceUntilIdle()
            assertEquals(0, source.saves)
            assertNotNull(vm.uiState.error)
            assertNotNull(vm.uiState.draft)
            vm.cancelEdit()
            vm.editProfile()
            assertEquals("12000", vm.uiState.goalInput)
        }

    @Test
    fun imageUrlsMustBeHttpsAndCanBeEmpty() {
        assertNull(profilePhotoUrlError(""))
        assertNull(profilePhotoUrlError(" https://example.com/image.png?size=small "))
        listOf(
            "http://example.com/image.png",
            "content://photo",
            "not a url",
            "https://",
            "https://user:pass@example.com/a",
        ).forEach {
            assertNotNull(profilePhotoUrlError(it))
        }
    }

    @Test
    fun imageUrlSavesDirectlyAndBlankRemovesPicture() =
        runTest(dispatcher) {
            val vm = viewModel()
            advanceUntilIdle()
            vm.editProfile()
            vm.setPhoto(" https://example.com/new ")
            vm.saveProfile()
            advanceUntilIdle()
            assertEquals("https://example.com/new", source.user.value?.photoUrl)
            assertNull(vm.uiState.draft)
            vm.editProfile()
            vm.setPhoto("  ")
            vm.saveProfile()
            advanceUntilIdle()
            assertNull(source.user.value?.photoUrl)
        }

    @Test
    fun invalidImageUrlKeepsDraftAndDoesNotSave() =
        runTest(dispatcher) {
            val vm = viewModel()
            advanceUntilIdle()
            vm.editProfile()
            vm.setPhoto("not a url")
            vm.saveProfile()
            advanceUntilIdle()
            assertNotNull(vm.uiState.error)
            assertNotNull(vm.uiState.draft)
            assertEquals(0, source.saves)
        }

    @Test
    fun showsCachedProfileAndFriendNamesWithoutRefreshing() =
        runTest(dispatcher) {
            val vm = viewModel()
            advanceUntilIdle()
            assertEquals("Alex", vm.uiState.profile.displayName)
            assertEquals(listOf("Jamie"), vm.uiState.friends)
            assertTrue(vm.uiState.hasProfile)
            assertFalse(vm.uiState.isLoading)
            assertEquals(0, source.refreshes)
        }

    @Test
    fun editsStaySeparateFromCacheAndCancelDiscardsPicture() =
        runTest(dispatcher) {
            val vm = viewModel()
            advanceUntilIdle()
            vm.editProfile()
            vm.updateDraft("Draft name", "Draft bio")
            vm.setPhoto("https://example.com/photo")
            source.user.value = source.user.value!!.copy(displayName = "Remote change")
            advanceUntilIdle()
            assertEquals("Draft name", vm.uiState.draft?.displayName)
            vm.cancelEdit()
            assertNull(vm.uiState.draft)
            assertEquals("Remote change", vm.uiState.profile.displayName)
            assertEquals(0, source.saves)
        }

    @Test
    fun savesTextAndPreservesUneditedSettings() =
        runTest(dispatcher) {
            val vm = viewModel()
            advanceUntilIdle()
            vm.editProfile()
            vm.updateDraft(" New name ", "New bio")
            vm.saveProfile()
            advanceUntilIdle()
            assertNull(vm.uiState.draft)
            assertEquals("New name", source.user.value?.displayName)
            assertEquals("alex", source.user.value?.username)
            assertEquals(12000, source.user.value?.dailyStepGoal)
            assertEquals(1, source.saves)
        }

    @Test
    fun invalidNameCannotBeSaved() =
        runTest(dispatcher) {
            val vm = viewModel()
            advanceUntilIdle()
            vm.editProfile()
            vm.updateDraft("", "Bio")
            vm.saveProfile()
            advanceUntilIdle()
            assertNotNull(vm.uiState.error)
            assertEquals(0, source.saves)
        }

    @Test
    fun failedSaveKeepsOldPictureAndDraftForRetry() =
        runTest(dispatcher) {
            val vm = viewModel()
            advanceUntilIdle()
            vm.editProfile()
            vm.setPhoto("https://example.com/new")
            source.saveFails = true
            vm.saveProfile()
            advanceUntilIdle()
            assertEquals("https://example.com/old", source.user.value?.photoUrl)
            assertEquals("https://example.com/new", vm.uiState.draft?.photoUrl)
            assertNotNull(vm.uiState.error)
            assertFalse(vm.uiState.isSaving)
            source.saveFails = false
            vm.saveProfile()
            advanceUntilIdle()
            assertEquals("https://example.com/new", source.user.value?.photoUrl)
            assertNull(vm.uiState.draft)
        }

    @Test
    fun visibilityFailureKeepsOriginalValue() =
        runTest(dispatcher) {
            val vm = viewModel()
            advanceUntilIdle()
            source.saveFails = true
            vm.setVisibility(false)
            advanceUntilIdle()
            assertTrue(vm.uiState.isVisible)
            assertNotNull(vm.uiState.error)
            source.saveFails = false
            vm.setVisibility(false)
            advanceUntilIdle()
            assertFalse(vm.uiState.isVisible)
        }

    @Test
    fun switchingAccountCancelsSaveAndClearsPreviousUser() =
        runTest(dispatcher) {
            val vm = viewModel()
            advanceUntilIdle()
            vm.editProfile()
            vm.setPhoto("https://example.com/new")
            source.saveGate = CompletableDeferred()
            vm.saveProfile()
            advanceUntilIdle()
            assertTrue(vm.uiState.isSaving)
            session.ids.value = null
            advanceUntilIdle()
            source.saveGate!!.complete(Unit)
            advanceUntilIdle()
            assertFalse(vm.uiState.hasProfile)
            assertEquals("", vm.uiState.profile.displayName)
            assertNull(vm.uiState.draft)
            assertTrue(vm.uiState.friends.isEmpty())
            assertEquals(0, source.saves)
        }

    @Test
    fun missingCacheShowsEmptyStateAndCanRetry() =
        runTest(dispatcher) {
            source.user.value = null
            val vm = viewModel()
            advanceUntilIdle()
            assertFalse(vm.uiState.hasProfile)
            assertNotNull(vm.uiState.error)
            vm.editProfile()
            assertNull(vm.uiState.draft)
            vm.retry()
            advanceUntilIdle()
            assertEquals(1, source.refreshes)
        }

    private class FakeSession : SessionProvider {
        val ids = MutableStateFlow<String?>("u1")
        override val currentUserId get() = ids.value
        override val userIdFlow = ids
    }

    private class FakeSource : ProfileDataSource {
        val steps = MutableStateFlow(8150)
        val stepDates = mutableListOf<String>()

        override fun watchDailySteps(
            userId: String,
            date: String,
        ) = steps.also { stepDates += date }

        val user = MutableStateFlow<User?>(User("u1", "alex", "Alex", photoUrl = "https://example.com/old", dailyStepGoal = 12000))
        var saves = 0
        var refreshes = 0
        var saveFails = false
        var saveGate: CompletableDeferred<Unit>? = null

        override fun watchProfile(userId: String) = user

        override fun watchFriendNames(userId: String) = MutableStateFlow(listOf("Jamie"))

        override suspend fun refresh(userId: String) {
            refreshes++
        }

        override suspend fun save(
            userId: String,
            name: String,
            bio: String,
            photoUrl: String?,
            dailyStepGoal: Int,
        ) {
            saveGate?.await()
            check(!saveFails)
            saves++
            user.value = user.value!!.copy(displayName = name, bio = bio, photoUrl = photoUrl, dailyStepGoal = dailyStepGoal)
        }

        override suspend fun setVisibility(
            userId: String,
            visible: Boolean,
        ) {
            saveGate?.await()
            check(!saveFails)
            user.value = user.value!!.copy(visible = visible)
        }
    }
}
