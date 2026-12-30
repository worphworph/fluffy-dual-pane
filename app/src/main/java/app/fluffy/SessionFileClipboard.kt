package app.fluffy

/** In-memory only. A cut is consumed only by its own successful worker. */
internal data class SessionFileClipboard<T>(
    val entry: Entry<T>? = null,
    val pending: Pending? = null,
    private val generation: Long = 0
) {
    data class Entry<T>(val sources: List<T>, val origin: T, val cut: Boolean, val generation: Long)
    data class Pending(val id: String, val generation: Long, val cut: Boolean)

    val canPaste: Boolean get() = entry != null && pending == null

    fun stage(sources: List<T>, origin: T, cut: Boolean): SessionFileClipboard<T> {
        val unique = sources.distinct()
        if (unique.isEmpty() || origin in unique) return this
        val id = generation + 1
        return copy(entry = Entry(unique, origin, cut, id), generation = id)
    }

    fun submitted(id: String, pasted: Entry<T>): SessionFileClipboard<T> =
        if (pending != null) this else copy(pending = Pending(id, pasted.generation, pasted.cut))

    fun finished(id: String, success: Boolean): SessionFileClipboard<T> {
        val job = pending ?: return this
        if (job.id != id) return this
        val consumed = success && job.cut && entry?.generation == job.generation
        return copy(entry = if (consumed) null else entry, pending = null)
    }
}
