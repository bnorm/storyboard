package dev.bnorm.storyboard

@DslMarker
internal annotation class StoryboardBuilderDsl

@StoryboardBuilderDsl
public interface StoryboardBuilder {
    public fun <T> scene(
        frames: List<T>,
        enterTransition: SceneEnterTransition = SceneEnterTransition.None,
        exitTransition: SceneExitTransition = SceneExitTransition.None,
        title: String? = null,
        content: SceneContent<T>,
    ): Scene<T>

    public fun scene(
        frameCount: Int = 1,
        enterTransition: SceneEnterTransition = SceneEnterTransition.None,
        exitTransition: SceneExitTransition = SceneExitTransition.None,
        title: String? = null,
        content: SceneContent<Int>,
    ): Scene<Int> {
        require(frameCount >= 0) { "frameCount must be greater than or equal to 0" }
        return scene((0..<frameCount).toList(), enterTransition, exitTransition, title, content)
    }
}
