package com.example.spotconnect.ui.profile

import androidx.lifecycle.ViewModelStore
import com.example.spotconnect.data.local.ProfileDataSource
import com.example.spotconnect.data.local.ProfilePhotoException
import com.example.spotconnect.data.local.User
import com.example.spotconnect.data.local.photoUploadError
import com.example.spotconnect.data.session.SessionProvider
import com.example.spotconnect.ui.viewmodels.BIO_LIMIT
import com.example.spotconnect.ui.viewmodels.DISPLAY_NAME_LIMIT
import com.example.spotconnect.ui.viewmodels.ProfileViewModel
import com.example.spotconnect.ui.viewmodels.bioError
import com.example.spotconnect.ui.viewmodels.displayNameError
import com.google.firebase.storage.StorageException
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

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun cleanup() {
        store.clear()
        Dispatchers.resetMain()
    }

    private fun viewModel() = ProfileViewModel(source, session).also { store.put("profile", it) }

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
    fun storageFailuresExplainPermissionsAndMissingBucket() {
        assertTrue(photoUploadError(StorageException.ERROR_NOT_AUTHORIZED).contains("rules"))
        assertTrue(photoUploadError(StorageException.ERROR_BUCKET_NOT_FOUND).contains("not configured"))
        assertTrue(photoUploadError(StorageException.ERROR_QUOTA_EXCEEDED).contains("quota"))
    }

    @Test
    fun photoFailureMessageReachesEditorAndKeepsDraft() =
        runTest(dispatcher) {
            val vm = viewModel()
            advanceUntilIdle()
            vm.editProfile()
            vm.setPhoto("content://new")
            source.photoError = ProfilePhotoException("Choose a picture smaller than 5 MB.")
            vm.saveProfile()
            advanceUntilIdle()
            assertEquals("Choose a picture smaller than 5 MB.", vm.uiState.error)
            assertNotNull(vm.uiState.draft)
            assertFalse(vm.uiState.isSaving)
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
            vm.setPhoto("content://photo")
            source.user.value = source.user.value!!.copy(displayName = "Remote change")
            advanceUntilIdle()
            assertEquals("Draft name", vm.uiState.draft?.displayName)
            vm.cancelEdit()
            assertNull(vm.uiState.draft)
            assertEquals("Remote change", vm.uiState.profile.displayName)
            assertEquals(0, source.uploads)
            assertEquals(0, source.saves)
        }

    @Test
    fun savesTextWithoutUploadAndPreservesUneditedSettings() =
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
            assertEquals(0, source.uploads)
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
    fun failedUploadKeepsOldPictureAndDraftForRetry() =
        runTest(dispatcher) {
            val vm = viewModel()
            advanceUntilIdle()
            vm.editProfile()
            vm.setPhoto("content://new")
            source.uploadFails = true
            vm.saveProfile()
            advanceUntilIdle()
            assertEquals("https://example.com/old", source.user.value?.photoUrl)
            assertEquals("content://new", vm.uiState.draft?.photoUri)
            assertNotNull(vm.uiState.error)
            assertFalse(vm.uiState.isSaving)
            source.uploadFails = false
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
    fun switchingAccountCancelsUploadAndClearsPreviousUser() =
        runTest(dispatcher) {
            val vm = viewModel()
            advanceUntilIdle()
            vm.editProfile()
            vm.setPhoto("content://new")
            source.uploadGate = CompletableDeferred()
            vm.saveProfile()
            advanceUntilIdle()
            assertTrue(vm.uiState.isSaving)
            session.ids.value = null
            advanceUntilIdle()
            source.uploadGate!!.complete(Unit)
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
        val user = MutableStateFlow<User?>(User("u1", "alex", "Alex", photoUrl = "https://example.com/old", dailyStepGoal = 12000))
        var saves = 0
        var uploads = 0
        var refreshes = 0
        var uploadFails = false
        var photoError: ProfilePhotoException? = null
        var saveFails = false
        var uploadGate: CompletableDeferred<Unit>? = null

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
        ) {
            check(!saveFails)
            saves++
            user.value = user.value!!.copy(displayName = name, bio = bio, photoUrl = photoUrl)
        }

        override suspend fun setVisibility(
            userId: String,
            visible: Boolean,
        ) {
            check(!saveFails)
            user.value = user.value!!.copy(visible = visible)
        }

        override suspend fun uploadPhoto(
            userId: String,
            uri: String,
        ): String {
            uploads++
            uploadGate?.await()
            photoError?.let { throw it }
            check(!uploadFails)
            return "https://example.com/new"
        }
    }
}
