package dev.tiago.tankoreader.ui.reader

/**
 * Who decides whether the system bars show while reading (immersive UI, AGENTS.md §5).
 *
 * Opening the next chapter replaces the reader, and the old one is disposed only after the new one
 * has started (navigation transition). Each reader registers here; the reader that arrived last
 * decides, so the one leaving can neither show the bars over the new chapter nor hide them for it.
 * When the last reader leaves, the bars come back (library, series). Main thread only.
 */
internal class SystemBarsRequests {
    /** Insertion order = arrival order; the last entry decides. */
    private val holders = LinkedHashMap<Any, Boolean>()

    /** [owner] wants the bars shown or hidden; returns whether the bars should show now. */
    fun update(owner: Any, show: Boolean): Boolean {
        holders[owner] = show
        return decision()
    }

    /** [owner] left the screen; returns whether the bars should show now. */
    fun release(owner: Any): Boolean {
        holders.remove(owner)
        return decision()
    }

    /** No reader on screen: the bars belong to the rest of the app again. */
    val isEmpty: Boolean get() = holders.isEmpty()

    private fun decision(): Boolean = holders.values.lastOrNull() ?: true
}
