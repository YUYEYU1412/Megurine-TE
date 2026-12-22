package moe.megurine.music.music.playback

internal fun <T> moveQueueItem(items: List<T>, from: Int, to: Int): List<T>? {
    if (from !in items.indices || to !in items.indices || from == to) return null
    val list = items.toMutableList()
    val item = list.removeAt(from)
    list.add(to, item)
    return list
}

internal fun <T> insertAfterCurrent(items: List<T>, currentIndex: Int, item: T): List<T> {
    val at = (currentIndex + 1).coerceIn(0, items.size)
    return items.toMutableList().also { it.add(at, item) }
}

internal fun <T> appendQueueItem(items: List<T>, item: T): List<T> = items + item

internal fun <T> removeQueueItemAt(items: List<T>, index: Int): List<T>? =
    if (index in items.indices) items.toMutableList().also { it.removeAt(index) } else null
