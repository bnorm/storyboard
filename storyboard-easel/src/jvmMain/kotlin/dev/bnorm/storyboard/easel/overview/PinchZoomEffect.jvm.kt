package dev.bnorm.storyboard.easel.overview

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import java.lang.reflect.Method
import java.lang.reflect.Proxy
import javax.swing.JComponent
import javax.swing.RootPaneContainer

/**
 * Window hosting the overview. Provided by `DesktopEasel` because Compose Desktop keeps its own
 * window composition local internal.
 */
internal val LocalOverviewWindow = staticCompositionLocalOf<RootPaneContainer?> { null }

/**
 * Forwards macOS trackpad magnification gestures to [onZoom].
 *
 * AWT only exposes these through the JDK-internal `com.apple.eawt.event` package, so this uses
 * reflection. The app must run with `--add-opens java.desktop/com.apple.eawt.event=ALL-UNNAMED`.
 * Without that flag, or on other platforms, registration fails and this does nothing.
 */
@Composable
internal actual fun PinchZoomEffect(onZoom: (Float) -> Unit) {
    val rootPane = LocalOverviewWindow.current?.rootPane ?: return
    val currentOnZoom by rememberUpdatedState(onZoom)
    DisposableEffect(rootPane) {
        val unregister = addMagnificationListener(rootPane) { magnification ->
            currentOnZoom(1f + magnification.toFloat())
        }
        onDispose { unregister?.invoke() }
    }
}

/**
 * Reflective handles for the `com.apple.eawt.event` gesture API. Looked up once per process.
 * Null when the classes are missing, like on Windows and Linux.
 */
private class GestureApi private constructor() {
    val gestureListener: Class<*> = Class.forName("com.apple.eawt.event.GestureListener")
    val magnificationListener: Class<*> = Class.forName("com.apple.eawt.event.MagnificationListener")
    private val magnificationEvent = Class.forName("com.apple.eawt.event.MagnificationEvent")
    val getMagnification: Method = magnificationEvent.getMethod("getMagnification")
    val consume: Method = magnificationEvent.getMethod("consume")
    private val utilities = Class.forName("com.apple.eawt.event.GestureUtilities")
    val addListener: Method =
        utilities.getMethod("addGestureListenerTo", JComponent::class.java, gestureListener)
    val removeListener: Method =
        utilities.getMethod("removeGestureListenerFrom", JComponent::class.java, gestureListener)

    companion object {
        val instance: GestureApi? by lazy {
            try {
                GestureApi()
            } catch (_: Throwable) {
                null
            }
        }
    }
}

/**
 * Set after the first failed registration. A missing `--add-opens` flag fails every attempt, so
 * later calls skip the work and the warning prints once.
 */
@Volatile
private var pinchUnavailable = false

/**
 * Registers a `com.apple.eawt.event.MagnificationListener` on [component] and returns a function
 * that removes it, or null if the gesture API is not available.
 */
private fun addMagnificationListener(
    component: JComponent,
    onMagnify: (Double) -> Unit,
): (() -> Unit)? {
    if (pinchUnavailable) {
        return null
    }
    return try {
        val api = GestureApi.instance ?: error("Gesture API not found")
        val listener = Proxy.newProxyInstance(
            api.magnificationListener.classLoader,
            arrayOf(api.magnificationListener),
        ) { proxy, method, args ->
            when (method.name) {
                "magnify" -> {
                    val event = args!![0]
                    onMagnify(api.getMagnification.invoke(event) as Double)
                    api.consume.invoke(event)
                    null
                }
                "equals" -> proxy === args?.get(0)
                "hashCode" -> System.identityHashCode(proxy)
                "toString" -> "OverviewMagnificationListener"
                else -> null
            }
        }

        api.addListener.invoke(null, component, listener)
        val unregister: () -> Unit = { api.removeListener.invoke(null, component, listener) }
        unregister
    } catch (_: Throwable) {
        pinchUnavailable = true
        warnPinchUnavailable()
        null
    }
}

/**
 * Prints how to enable trackpad pinch. Only macOS has the gesture API, so other platforms stay
 * silent.
 */
private fun warnPinchUnavailable() {
    if (!System.getProperty("os.name").orEmpty().startsWith("Mac")) {
        return
    }
    System.err.println(
        "Storyboard: trackpad pinch zoom in the overview is disabled. To enable it, add the JVM argument " +
            "--add-opens=java.desktop/com.apple.eawt.event=ALL-UNNAMED",
    )
}
