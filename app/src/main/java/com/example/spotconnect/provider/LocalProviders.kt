package com.example.spotconnect.provider

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * The app-wide objects a composable may read.
 *
 * `static` is deliberate: these objects are created once for the whole process and never swapped,
 * so Compose does not have to track reads of this local for recomposition. A value that can change,
 * such as who is signed in, is exposed as a flow on [AppServices.session] instead of being provided
 * as a new local.
 *
 * The default throws, because a screen outside the provider is a programming mistake, not a state
 * the app can be in.
 */
val LocalAppServices =
    staticCompositionLocalOf<AppServices> {
        error("No AppServices provided. Wrap the UI with AppProviders(services = application).")
    }

/**
 * Provides [services] to everything below, and nothing else.
 *
 * Called once, above the router, so screens read the same repositories the sync writes to. This is
 * the provider pattern in its smallest useful form: one place supplies the object graph, and every
 * consumer asks for it by name rather than reconstructing it from a `Context`.
 */
@Composable
fun AppProviders(
    services: AppServices,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalAppServices provides services, content = content)
}
