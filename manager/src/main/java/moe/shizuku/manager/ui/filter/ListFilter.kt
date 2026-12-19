package moe.shizuku.manager.ui.filter

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable

/** A field's name in storage: renaming one forgets every list's clause on it. */
@JvmInline value class FieldId(val value: String)

enum class Operator {
    /** "is", or "is either of" with more than one value: the row has at least one of them. */
    IS,

    /** The row has none of them. */
    IS_NOT,
}

/** One field's condition, over the values' stored forms. */
data class Clause(val operator: Operator, val values: Set<String>) {
    init {
        require(values.isNotEmpty()) { "A clause with no values is no clause" }
    }

    fun admits(facet: Set<String>): Boolean =
        when (operator) {
            IS -> values.any { it in facet }
            IS_NOT -> values.none { it in facet }
        }
}

/** A value offered in the sheet, with the rows that have it. */
data class FilterOption<V>(val value: V, val key: String, val count: Int)

/**
 * How a field's values are kept in storage; [read] refuses a value the list no longer has, such as a user who is gone.
 */
class StoredForm<V : Any>(val write: (V) -> String, val read: (String) -> V?) {
    companion object {
        /** Text that is its own value: events and tags are whatever the log holds. */
        val Text: StoredForm<String> = StoredForm({ it }, { it })

        /** By lowercased name: renaming an entry forgets the clauses on it. */
        fun <E : Enum<E>> of(entries: List<E>): StoredForm<E> =
            StoredForm({ it.name.lowercase() }, { stored -> entries.firstOrNull { it.name.lowercase() == stored } })
    }
}

/**
 * Something a list's rows can be filtered on. A row's [facet] is a set: an app can be both System and Hidden. [known]
 * values are offered even when no row has them, in their order.
 */
class FilterField<R, V : Any>(
    val id: FieldId,
    @param:StringRes val label: Int,
    private val facet: (R) -> Set<V>,
    private val stored: StoredForm<V>,
    val valueLabel: @Composable (V) -> String,
    private val known: List<V> = emptyList(),
) {
    fun keysOf(row: R): Set<String> = facet(row).mapTo(HashSet(), stored.write)

    /** The same field over rows that carry an [R], read off each by [part]: one field, many row types. */
    fun <S> on(part: (S) -> R): FilterField<S, V> =
        FilterField(id, label, { facet(part(it)) }, stored, valueLabel, known)

    fun valueOf(key: String): V? = stored.read(key)

    @Composable fun labelOf(key: String): String = stored.read(key)?.let { valueLabel(it) } ?: key

    fun options(rows: List<R>): List<FilterOption<V>> {
        val counts = rows.flatMap(facet).groupingBy { it }.eachCount()
        val rest = counts.keys.filterNot { it in known }.sortedWith(compareBy({ -counts.getValue(it) }, stored.write))
        return (known + rest).map { FilterOption(it, stored.write(it), counts[it] ?: 0) }
    }
}

/** A list's fields, each id once. */
class FilterFields<R>(val all: List<FilterField<R, *>>) {
    private val byId = all.associateBy { it.id }

    init {
        require(byId.size == all.size) { "Two fields share an id" }
    }

    operator fun get(id: FieldId): FilterField<R, *>? = byId[id]
}

/**
 * A list's clauses, at most one per field, all of which must hold. Kept in the order they were added, which is the
 * order the pills read in.
 */
data class ListFilter(val clauses: Map<FieldId, Clause> = emptyMap()) {

    /** A clause on a field [fields] lacks holds for every row: [within] is what drops it. */
    fun <R> matches(row: R, fields: FilterFields<R>): Boolean = clauses.all { (id, clause) ->
        fields[id]?.let { clause.admits(it.keysOf(row)) } ?: true
    }

    /** Faceted, as Linear counts: each value against the rows every other clause leaves. */
    fun <R, V : Any> options(field: FilterField<R, V>, rows: List<R>, fields: FilterFields<R>): List<FilterOption<V>> {
        val others = without(field.id)
        return field.options(rows.filter { others.matches(it, fields) })
    }

    /** [operator] applies only when this starts the field's clause; an existing clause keeps its own. */
    fun toggled(field: FieldId, key: String, operator: Operator): ListFilter {
        val clause = clauses[field]
        val values = clause?.values.orEmpty().let { if (key in it) it - key else it + key }
        return if (values.isEmpty()) {
            without(field)
        } else {
            ListFilter(clauses + (field to Clause(clause?.operator ?: operator, values)))
        }
    }

    fun withOperator(field: FieldId, operator: Operator): ListFilter {
        val clause = clauses[field] ?: return this
        return ListFilter(clauses + (field to clause.copy(operator = operator)))
    }

    fun without(field: FieldId): ListFilter = ListFilter(clauses - field)

    /** Both filters' clauses; [other]'s wins where they share a field. */
    operator fun plus(other: ListFilter): ListFilter = ListFilter(clauses + other.clauses)

    /** Drops what the list no longer has: fields, and values that no longer parse; a clause left empty goes too. */
    fun within(fields: FilterFields<*>): ListFilter =
        ListFilter(
            clauses
                .mapNotNull { (id, clause) ->
                    val field = fields[id] ?: return@mapNotNull null
                    val values = clause.values.filterTo(LinkedHashSet()) { field.valueOf(it) != null }
                    if (values.isEmpty()) null else id to clause.copy(values = values)
                }
                .toMap(LinkedHashMap())
        )

    fun encode(): String = ListFilterCodec.encode(this)

    companion object {
        val None = ListFilter()

        /** Nothing stored, or nothing readable, is [defaults]; a cleared filter stays cleared. */
        fun decode(stored: String?, defaults: ListFilter): ListFilter = ListFilterCodec.decode(stored, defaults)
    }
}

/** One line per clause, its field, operator and values separated by tabs, after a version line. */
private object ListFilterCodec {
    private const val VERSION = "v2"
    private const val SEPARATOR = "\t"
    private const val LINE = "\n"
    private const val CLAUSE_TOKENS_MIN = 3
    private val ESCAPED = mapOf('\\' to '\\', 't' to '\t', 'n' to '\n')

    fun encode(filter: ListFilter): String =
        (listOf(VERSION) +
                filter.clauses.map { (id, clause) ->
                    (listOf(id.value, clause.operator.stored()) + clause.values).joinToString(SEPARATOR) { escape(it) }
                })
            .joinToString(LINE)

    fun decode(stored: String?, defaults: ListFilter): ListFilter {
        val lines = stored?.split(LINE)
        if (lines == null || lines.first() != VERSION) return defaults
        val read = lines.drop(1).map(::decodeClause)
        val clauses = read.filterNotNull()
        val readable = clauses.size == read.size && clauses.map { it.first }.toSet().size == clauses.size
        return if (readable) ListFilter(clauses.toMap(LinkedHashMap())) else defaults
    }

    private fun decodeClause(line: String): Pair<FieldId, Clause>? {
        val raw = line.split(SEPARATOR)
        val tokens = raw.mapNotNull(::unescape)
        val operator = tokens.getOrNull(1)?.let { stored -> Operator.entries.firstOrNull { it.stored() == stored } }
        val whole = tokens.size == raw.size && tokens.size >= CLAUSE_TOKENS_MIN
        return if (whole && operator != null) {
            FieldId(tokens[0]) to Clause(operator, tokens.drop(2).toCollection(LinkedHashSet()))
        } else {
            null
        }
    }

    private fun Operator.stored(): String =
        when (this) {
            IS -> "is"
            IS_NOT -> "is_not"
        }

    private fun escape(text: String): String = text.replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n")

    /** Null for a backslash that starts no escape [escape] writes. */
    private fun unescape(text: String): String? {
        val out = StringBuilder(text.length)
        var escaping = false
        var broken = false
        for (char in text) {
            when {
                escaping -> {
                    ESCAPED[char]?.let(out::append) ?: run { broken = true }
                    escaping = false
                }
                char == '\\' -> escaping = true
                else -> out.append(char)
            }
        }
        return if (broken || escaping) null else out.toString()
    }
}
