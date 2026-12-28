package com.styleconverter.runtime.images

/**
 * What is decoded stays for the next box that shows it, up to [limit] bytes; then what was used longest ago goes. A box on
 * screen holds its picture itself, so it keeps it. The newest entry stays, however large it is. Main thread only.
 *
 * A key is the `src` as the document has it, a whole `data:` string too: a JVM string counts its hash once and the
 * document hands in the same string every time, so looking it up does not read it again.
 *
 * Twin: PictureCache.swift.
 */
internal class PictureCache<V : Any>(private val limit: Long, private val bytes: (String, V) -> Long) {

    private val entries = LinkedHashMap<String, V>(16, 0.75f, true)

    /** The bytes of all entries. */
    var size = 0L
        private set
    val count: Int get() = entries.size

    operator fun get(key: String): V? = entries[key]

    operator fun set(key: String, value: V) {
        entries.put(key, value)?.let { size -= bytes(key, it) }
        size += bytes(key, value)
        val oldest = entries.entries.iterator()
        while (size > limit && entries.size > 1) {
            val (k, v) = oldest.next()
            size -= bytes(k, v)
            oldest.remove()
        }
    }

    fun clear() {
        entries.clear()
        size = 0
    }

    companion object {
        /** An eighth of what the process may use, at most 64 MB: some 16 pictures as large as a phone's screen. */
        fun limit(memory: Long): Long = minOf(memory / 8, 64L shl 20)
    }
}
