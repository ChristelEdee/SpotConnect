package com.example.spotconnect.permissions

import android.Manifest
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The Home map asks for precise location, and Android 12+ only offers precise when coarse is
 * requested in the same call, so both must be in the prompt.
 */
@RunWith(AndroidJUnit4::class)
class AppPermissionsTest {
    @Test
    fun android12AndNewerAskForPreciseAndApproximateTogether() {
        assumeTrue(Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)

        val required = AppPermissions.required()

        assertTrue(required.contains(Manifest.permission.ACCESS_FINE_LOCATION))
        assertTrue(required.contains(Manifest.permission.ACCESS_COARSE_LOCATION))
    }
}
