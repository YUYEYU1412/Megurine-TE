package moe.megurine.music.music.store

internal class LruCacheMap<K, V>(private val maxSize: Int) {
    private val map = object : LinkedHashMap<K, V>(maxSize.coerceAtLeast(1), 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>?): Boolean =
            size > maxSize
    }

    @Synchronized
    operator fun get(key: K): V? = map[key]

    @Synchronized
    operator fun set(key: K, value: V) {
        map[key] = value
    }

    @Synchronized
    fun put(key: K, value: V) {
        map[key] = value
    }

    @Synchronized
    fun getOrPut(key: K, defaultValue: () -> V): V {
        val existing = map[key]
        if (existing != null) return existing
        val created = defaultValue()
        map[key] = created
        return created
    }

    @Synchronized
    fun contains(key: K): Boolean = map.containsKey(key)

    @Synchronized
    fun remove(key: K): V? = map.remove(key)

    @Synchronized
    fun clear() = map.clear()

    @Synchronized
    fun size(): Int = map.size

    @Synchronized
    fun snapshot(): Map<K, V> = LinkedHashMap(map)

    @Synchronized
    fun removeIf(predicate: (K) -> Boolean) {
        val iterator = map.keys.iterator()
        while (iterator.hasNext()) {
            if (predicate(iterator.next())) iterator.remove()
        }
    }
}
