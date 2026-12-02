package com.example.spotconnect.ui.steps

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.spotconnect.data.session.SessionProvider
import com.example.spotconnect.data.steps.StepCounterRepository
import com.example.spotconnect.provider.LocalAppServices

/** What a screen should show for today's steps. */
sealed interface StepCountStatus {
    /** The app hasn't asked for the "Physical activity" permission yet. */
    data object PermissionNeeded : StepCountStatus

    /** The user refused the permission, so it has to be turned on in the phone's settings. */
    data object PermissionDenied : StepCountStatus

    /** The phone has no step counter sensor. */
    data object SensorUnavailable : StepCountStatus

    /** Nobody is signed in, so there is no one to count the steps for. */
    data object NotSignedIn : StepCountStatus

    /**
     * Nothing has been counted today yet, and the step counter hasn't sent its first reading. Shown
     * instead of a 0 that would look stuck on a fresh install or a new day.
     */
    data object WaitingForSteps : StepCountStatus

    /**
     * @property countedSince when counting started part-way through today (milliseconds since the
     * epoch), because earlier steps couldn't be known; null when [steps] covers the whole day.
     */
    data class Counting(
        val steps: Int,
        val countedSince: Long? = null,
    ) : StepCountStatus
}

/**
 * @property status what to show for today's steps.
 * @property onActionClick asks for the permission, or opens the app's settings if it was refused.
 */
class StepCountState(
    val status: StepCountStatus,
    val onActionClick: () -> Unit,
)

/**
 * Today's step count for the signed-in user, ready to show on a screen.
 *
 * The step counter sensor is only listened to while the screen is visible. Steps taken in the
 * meantime are still counted the next time it is shown.
 */
@Composable
fun rememberStepCountState(): StepCountState {
    val context = LocalContext.current
    val session: SessionProvider = LocalAppServices.current.session
    val userId by session.userIdFlow.collectAsStateWithLifecycle(initialValue = session.currentUserId)

    // A different account gets its own repository, so steps are never credited to the previous user.
    val repository =
        remember(context, userId) {
            userId?.let { StepCounterRepository.create(context.applicationContext, it) }
        }

    var hasPermission by remember { mutableStateOf(hasActivityRecognitionPermission(context)) }
    var wasRefused by rememberSaveable { mutableStateOf(false) }
    val permissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            hasPermission = granted
            wasRefused = !granted
        }

    // The permission can also be changed in the phone's settings, so check again whenever the
    // app comes back to the front.
    LifecycleResumeEffect(context) {
        hasPermission = hasActivityRecognitionPermission(context)
        onPauseOrDispose { }
    }

    val status =
        if (repository == null) {
            StepCountStatus.NotSignedIn
        } else {
            when {
                !repository.isSensorAvailable -> StepCountStatus.SensorUnavailable
                !hasPermission && wasRefused -> StepCountStatus.PermissionDenied
                !hasPermission -> StepCountStatus.PermissionNeeded
                else -> {
                    val stepsFlow = remember(repository) { repository.todaySteps() }
                    val initialSteps = remember(repository) { repository.lastKnownToday() }
                    val today by stepsFlow.collectAsStateWithLifecycle(initialValue = initialSteps)
                    today?.let { StepCountStatus.Counting(it.steps, it.countedSince) } ?: StepCountStatus.WaitingForSteps
                }
            }
        }

    return StepCountState(
        status = status,
        onActionClick = {
            when (status) {
                StepCountStatus.PermissionNeeded ->
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        permissionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                    }

                StepCountStatus.PermissionDenied ->
                    context.startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            "package:${context.packageName}".toUri(),
                        ),
                    )

                else -> Unit
            }
        },
    )
}

// Before Android 10 the step counter didn't need a permission.
private fun hasActivityRecognitionPermission(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) ==
        PackageManager.PERMISSION_GRANTED
