package dev.bnorm.storyboard.text.magic

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.AnnotatedString
import kotlin.concurrent.atomics.AtomicLong
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.jvm.JvmName

const val DefaultMoveDurationMillis = 300
const val DefaultFadeDurationMillis = 300
const val DefaultDelayDurationMillis = 0

@Composable
fun MagicText(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    // Used to time FadeOut --(Delay)-> Move --(Delay)-> FadeIn animations.
    moveDurationMillis: Int = DefaultMoveDurationMillis,
    fadeDurationMillis: Int = DefaultFadeDurationMillis,
    delayDurationMillis: Int = DefaultDelayDurationMillis,
) {
    val words = remember(text) { text.toWords() }
    val transition = updateTransition(words)
    MagicText(transition, modifier, moveDurationMillis, fadeDurationMillis, delayDurationMillis)
}

@Composable
@JvmName("MagicTextAnnotatedString")
fun MagicText(
    transition: Transition<AnnotatedString>,
    modifier: Modifier = Modifier,
    // Used to time FadeOut --(Delay)-> Move --(Delay)-> FadeIn animations.
    moveDurationMillis: Int = DefaultMoveDurationMillis,
    fadeDurationMillis: Int = DefaultFadeDurationMillis,
    delayDurationMillis: Int = DefaultDelayDurationMillis,
) {
    val worlds = transition.createChildTransition { remember(it) { it.toWords() } }
    MagicText(worlds, modifier, moveDurationMillis, fadeDurationMillis, delayDurationMillis)
}

@Composable
fun MagicText(
    tokenizedText: List<AnnotatedString>,
    modifier: Modifier = Modifier,
    // Used to time FadeOut --(Delay)-> Move --(Delay)-> FadeIn animations.
    moveDurationMillis: Int = DefaultMoveDurationMillis,
    fadeDurationMillis: Int = DefaultFadeDurationMillis,
    delayDurationMillis: Int = DefaultDelayDurationMillis,
) {
    val transition = updateTransition(tokenizedText)
    MagicText(transition, modifier, moveDurationMillis, fadeDurationMillis, delayDurationMillis)
}

@Composable
@JvmName("MagicTextList")
fun MagicText(
    transition: Transition<List<AnnotatedString>>,
    modifier: Modifier = Modifier,
    // Used to time FadeOut --(Delay)-> Move --(Delay)-> FadeIn animations.
    moveDurationMillis: Int = DefaultMoveDurationMillis,
    fadeDurationMillis: Int = DefaultFadeDurationMillis,
    delayDurationMillis: Int = DefaultDelayDurationMillis,
) {
    val moveDelay = delayDurationMillis + fadeDurationMillis
    val fadeInDelay = 2 * delayDurationMillis + fadeDurationMillis + moveDurationMillis
    MagicText(
        transition = transition,
        modifier = modifier,
        moveSpec = tween(moveDurationMillis, delayMillis = moveDelay, easing = EaseInOut),
        fadeOutSpec = tween(fadeDurationMillis, easing = EaseOutCubic),
        fadeInSpec = tween(fadeDurationMillis, delayMillis = fadeInDelay, easing = EaseInCubic),
        crossFadeSpec = tween(moveDurationMillis, delayMillis = moveDelay, easing = EaseInOut),
    )
}

/**
 * Animates changes to [text] with a separate animation spec for each part of the change.
 *
 * Each spec sets its own delay, so the parts can run one after another or at the same time. The default specs have no
 * delays, so this runs the fade out, move and fade in at the same time:
 * ```kotlin
 * MagicText(text, moveSpec = tween(DefaultMoveDurationMillis, easing = EaseInOut))
 * ```
 *
 * [moveSpec] has no default, so calls without it resolve to the duration overloads.
 *
 * @param moveSpec animates the bounds of words that stay between states.
 * @param fadeOutSpec fades out words that leave.
 * @param fadeInSpec fades in words that arrive.
 * @param crossFadeSpec cross-fades words that stay but change style. Match its duration and delay to [moveSpec].
 */
@Composable
fun MagicText(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    moveSpec: FiniteAnimationSpec<Rect>,
    fadeOutSpec: FiniteAnimationSpec<Float> = tween(DefaultFadeDurationMillis, easing = EaseOutCubic),
    fadeInSpec: FiniteAnimationSpec<Float> = tween(DefaultFadeDurationMillis, easing = EaseInCubic),
    crossFadeSpec: FiniteAnimationSpec<Float> = tween(DefaultMoveDurationMillis, easing = EaseInOut),
) {
    val words = remember(text) { text.toWords() }
    val transition = updateTransition(words)
    MagicText(transition, modifier, moveSpec, fadeOutSpec, fadeInSpec, crossFadeSpec)
}

/** Same as the [AnnotatedString] spec overload of [MagicText], driven by [transition]. */
@Composable
@JvmName("MagicTextAnnotatedString")
fun MagicText(
    transition: Transition<AnnotatedString>,
    modifier: Modifier = Modifier,
    moveSpec: FiniteAnimationSpec<Rect>,
    fadeOutSpec: FiniteAnimationSpec<Float> = tween(DefaultFadeDurationMillis, easing = EaseOutCubic),
    fadeInSpec: FiniteAnimationSpec<Float> = tween(DefaultFadeDurationMillis, easing = EaseInCubic),
    crossFadeSpec: FiniteAnimationSpec<Float> = tween(DefaultMoveDurationMillis, easing = EaseInOut),
) {
    val worlds = transition.createChildTransition { remember(it) { it.toWords() } }
    MagicText(worlds, modifier, moveSpec, fadeOutSpec, fadeInSpec, crossFadeSpec)
}

/** Same as the [AnnotatedString] spec overload of [MagicText], driven by [tokenizedText]. */
@Composable
fun MagicText(
    tokenizedText: List<AnnotatedString>,
    modifier: Modifier = Modifier,
    moveSpec: FiniteAnimationSpec<Rect>,
    fadeOutSpec: FiniteAnimationSpec<Float> = tween(DefaultFadeDurationMillis, easing = EaseOutCubic),
    fadeInSpec: FiniteAnimationSpec<Float> = tween(DefaultFadeDurationMillis, easing = EaseInCubic),
    crossFadeSpec: FiniteAnimationSpec<Float> = tween(DefaultMoveDurationMillis, easing = EaseInOut),
) {
    val transition = updateTransition(tokenizedText)
    MagicText(transition, modifier, moveSpec, fadeOutSpec, fadeInSpec, crossFadeSpec)
}

/** Same as the [AnnotatedString] spec overload of [MagicText], driven by [transition]. */
@Composable
@JvmName("MagicTextList")
fun MagicText(
    transition: Transition<List<AnnotatedString>>,
    modifier: Modifier = Modifier,
    moveSpec: FiniteAnimationSpec<Rect>,
    fadeOutSpec: FiniteAnimationSpec<Float> = tween(DefaultFadeDurationMillis, easing = EaseOutCubic),
    fadeInSpec: FiniteAnimationSpec<Float> = tween(DefaultFadeDurationMillis, easing = EaseInCubic),
    crossFadeSpec: FiniteAnimationSpec<Float> = tween(DefaultMoveDurationMillis, easing = EaseInOut),
) {
    val child = transition.createSharedTextTransition()
    MagicTextInternal(child, modifier, moveSpec, fadeOutSpec, fadeInSpec, crossFadeSpec)
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun MagicTextInternal(
    transition: Transition<List<SharedText>>,
    modifier: Modifier,
    moveSpec: FiniteAnimationSpec<Rect>,
    fadeOutSpec: FiniteAnimationSpec<Float>,
    fadeInSpec: FiniteAnimationSpec<Float>,
    crossFadeSpec: FiniteAnimationSpec<Float>,
) {
    SharedTransitionLayout(modifier) {
        transition.AnimatedContent(
            transitionSpec = {
                fadeIn(fadeInSpec) togetherWith fadeOut(fadeOutSpec) using SizeTransform(clip = false)
            },
            modifier = Modifier.wrapContentSize(align = Alignment.TopStart, unbounded = true)
        ) { parts ->
            @Composable
            fun SharedText.toModifier(): Modifier {
                return if (key == null) {
                    Modifier
                } else {
                    Modifier.sharedBounds(
                        rememberSharedContentState(key),
                        animatedVisibilityScope = this@AnimatedContent,
                        enter = if (crossFade) { fadeIn(crossFadeSpec) } else { EnterTransition.None },
                        exit = if (crossFade) { fadeOut(crossFadeSpec) } else { ExitTransition.None },
                        boundsTransform = { _, _ -> moveSpec },
                    )
                }
            }

            Column(horizontalAlignment = Alignment.Start) {
                val iterator = parts.iterator()
                while (iterator.hasNext()) {
                    Row {
                        var itemCount = 0
                        while (iterator.hasNext()) {
                            val sharedText = iterator.next().takeIf { it.value.text != "\n" }
                            if (sharedText != null) {
                                Text(sharedText.value, sharedText.toModifier().alignByBaseline())
                                itemCount++
                            } else {
                                if (itemCount == 0) Text("") // Need something in the row...
                                break
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalAtomicApi::class)
@Composable
private fun Transition<List<AnnotatedString>>.createSharedTextTransition(): Transition<List<SharedText>> {
    // TODO this is still not great...
    //  - switching from element to bounds seems to break everything
    val key: AtomicLong = remember { AtomicLong(0) }
    var previousState by remember { mutableStateOf<List<SharedText>>(emptyList()) }
    val child = createChildTransition("SharedText") { targetState ->
        remember(targetState) { findShared(key, previousState, targetState.flatMap { toLines(it) }) }
    }

    // TODO doing this in remember seems broken...
    remember(child.currentState, child.targetState) {
        // When we reach the target state, update the previous state.
        if (child.currentState == child.targetState) {
            previousState = child.currentState
        }
    }

    return child
}

private fun toLines(string: AnnotatedString): List<AnnotatedString> = buildList {
    return buildList {
        var offset = 0
        while (true) {
            val index = string.indexOf('\n', offset)
            if (index == -1) break

            if (index > offset) add(string.subSequence(offset, index))
            add(AnnotatedString("\n"))
            offset = index + 1
        }
        if (offset < string.length) {
            add(string.subSequence(offset, string.length))
        }
    }
}
