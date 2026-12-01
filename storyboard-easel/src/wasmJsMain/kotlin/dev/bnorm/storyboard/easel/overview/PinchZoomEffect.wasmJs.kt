package dev.bnorm.storyboard.easel.overview

import androidx.compose.runtime.Composable

// Browsers report trackpad pinch as Ctrl + wheel, which the overview handles as a scroll event.
@Composable
internal actual fun PinchZoomEffect(onZoom: (Float) -> Unit) {
}
