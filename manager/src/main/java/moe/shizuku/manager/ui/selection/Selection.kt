package moe.shizuku.manager.ui.selection

/** A list's selection mode: off, or on with the rows picked, never none of them. */
sealed interface Selection<out K> {
    val keys: Set<K>

    data object Off : Selection<Nothing> {
        override val keys: Set<Nothing>
            get() = emptySet()
    }

    data class On<K>(override val keys: Set<K>) : Selection<K> {
        init {
            require(keys.isNotEmpty()) { "Selecting nothing is not selecting" }
        }
    }
}

private fun <K> selectionOf(keys: Set<K>): Selection<K> = if (keys.isEmpty()) Selection.Off else Selection.On(keys)

/** A long press starts selecting at the row; unticking the last row stops. */
fun <K> Selection<K>.toggled(key: K): Selection<K> = selectionOf(if (key in keys) keys - key else keys + key)

/** Select all is what is shown; pressed again with all of it selected, it clears what is shown. */
fun <K> Selection<K>.withAllShown(shown: List<K>): Selection<K> =
    selectionOf(if (keys.containsAll(shown)) keys - shown.toSet() else keys + shown)

/** Drops rows the list no longer has. */
fun <K> Selection<K>.within(present: Set<K>): Selection<K> = selectionOf(keys intersect present)

/** What a bulk action changes: the selected rows the list shows, in its order, never a pinned one. */
fun <K> Selection<K>.targets(shown: List<K>, pinned: Set<K> = emptySet()): List<K> = shown.filter {
    it in keys && it !in pinned
}
