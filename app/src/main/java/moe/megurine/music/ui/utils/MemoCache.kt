package moe.megurine.music.ui.utils

/**
 * Lightweight cross-composition memoization keyed by call-site tag + object identity.
 *
 * A page is torn down whenever NavDisplay trims older back-stack entries; when it is
 * composed again in the same frame remember() starts empty, so expensive whole-library
 * sorting/grouping would run again on the main thread. Keeping those results
 * process-wide makes re-composition pay only for Compose itself.
 */
internal object MemoCache {
    private class Entry(
        val tag: String,
        val refs: Array<Any?>,
        val equalsKeys: Array<Any?>,
        val value: Any?,
    )

    private const val MAX_ENTRIES = 16

    private val entries = ArrayDeque<Entry>()

    @Suppress("UNCHECKED_CAST")
    fun <T : Any> get(
        tag: String,
        refs: Array<Any?>,
        equalsKeys: Array<Any?> = EMPTY,
        compute: () -> T,
    ): T {
        synchronized(this) {
            for (e in entries) {
                if (e.tag != tag || e.refs.size != refs.size || e.equalsKeys.size != equalsKeys.size) continue
                var same = true
                for (i in refs.indices) if (e.refs[i] !== refs[i]) { same = false; break }
                if (same) for (i in equalsKeys.indices) if (e.equalsKeys[i] != equalsKeys[i]) { same = false; break }
                if (same) return e.value as T
            }
        }
        val value = compute()
        synchronized(this) {
            entries.addFirst(Entry(tag, refs.copyOf(), equalsKeys.copyOf(), value))
            while (entries.size > MAX_ENTRIES) entries.removeLast()
        }
        return value
    }

    private val EMPTY = emptyArray<Any?>()
}
