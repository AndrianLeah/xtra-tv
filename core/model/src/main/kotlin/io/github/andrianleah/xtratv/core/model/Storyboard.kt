package io.github.andrianleah.xtratv.core.model

/**
 * A past broadcast's seek previews: [count] frames of [width]×[height], one every [intervalSeconds], laid out
 * [cols]×[rows] on each sprite sheet of [images] (full URLs), in order.
 */
data class Storyboard(
    val images: List<String>,
    val cols: Int,
    val rows: Int,
    val width: Int,
    val height: Int,
    val intervalSeconds: Int,
    val count: Int,
)
