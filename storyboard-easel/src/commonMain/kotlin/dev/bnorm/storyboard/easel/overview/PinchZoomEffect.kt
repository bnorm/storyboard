package dev.bnorm.storyboard.easel.overview

import androidx.compose.runtime.Composable

/**
 * Listens for platform pinch gestures that Compose does not deliver as pointer events,
 * and calls [onZoom] with a multiplicative zoom factor for each gesture update.
 */
@Composable
internal expect fun PinchZoomEffect(onZoom: (Float) -> Unit)
