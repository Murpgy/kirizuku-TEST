package moe.shizuku.manager.ui.filter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Linear's filters: values within a clause are either-of, clauses all hold, and a stored filter outlives a restart. */
class ListFilterTest {

    private enum class Kind {
        USER,
        SYSTEM,
        HIDDEN,
    }

    private data class Row(val kinds: Set<Kind>, val user: Int)

    private val kindId = FieldId("kind")
    private val userId = FieldId("user")

    private fun kindField() =
        FilterField<Row, Kind>(
            id = kindId,
            label = 0,
            facet = { it.kinds },
            stored = StoredForm.of(Kind.entries),
            valueLabel = { it.name },
            known = Kind.entries,
        )

    private fun userField(present: Set<Int>) =
        FilterField<Row, Int>(
            id = userId,
            label = 0,
            facet = { setOf(it.user) },
            stored = StoredForm({ it.toString() }, { stored -> stored.toIntOrNull()?.takeIf { it in present } }),
            valueLabel = { it.toString() },
            known = present.sorted(),
        )

    private fun fields(present: Set<Int> = setOf(0, 10)) = FilterFields(listOf(kindField(), userField(present)))

    private val userApp = Row(setOf(Kind.USER), user = 0)
    private val systemApp = Row(setOf(Kind.SYSTEM), user = 0)
    private val hiddenSystemApp = Row(setOf(Kind.SYSTEM, Kind.HIDDEN), user = 0)
    private val workUserApp = Row(setOf(Kind.USER), user = 10)

    private fun filterOf(vararg clauses: Pair<FieldId, Clause>) = ListFilter(linkedMapOf(*clauses))

    @Test
    fun `is admits a row whose facet holds any chosen value, though it holds others too`() {
        val filter = filterOf(kindId to Clause(Operator.IS, setOf("hidden")))

        assertTrue(filter.matches(hiddenSystemApp, fields()))
        assertFalse(filter.matches(systemApp, fields()))
    }

    @Test
    fun `is not refuses a row whose facet holds any chosen value, though it holds others too`() {
        val filter = filterOf(kindId to Clause(Operator.IS_NOT, setOf("hidden")))

        assertFalse(filter.matches(hiddenSystemApp, fields()))
        assertTrue(filter.matches(systemApp, fields()))
    }

    @Test
    fun `values within a clause are either of`() {
        val filter = filterOf(kindId to Clause(Operator.IS, setOf("user", "hidden")))

        assertEquals(
            listOf(userApp, hiddenSystemApp, workUserApp),
            listOf(userApp, systemApp, hiddenSystemApp, workUserApp).filter { filter.matches(it, fields()) },
        )
    }

    @Test
    fun `every clause must hold`() {
        val filter =
            filterOf(
                kindId to Clause(Operator.IS, setOf("user")),
                userId to Clause(Operator.IS, setOf("10")),
            )

        assertEquals(
            listOf(workUserApp),
            listOf(userApp, systemApp, hiddenSystemApp, workUserApp).filter { filter.matches(it, fields()) },
        )
    }

    @Test
    fun `no clause admits every row`() {
        assertTrue(ListFilter.None.matches(systemApp, fields()))
    }

    @Test
    fun `each value counts the rows the other clauses leave, its own clause aside`() {
        val rows = listOf(userApp, systemApp, hiddenSystemApp, workUserApp)
        val filter =
            filterOf(
                kindId to Clause(Operator.IS, setOf("user")),
                userId to Clause(Operator.IS, setOf("0")),
            )

        val kinds = filter.options(kindField(), rows, fields()).associate { it.value to it.count }
        val users = filter.options(userField(setOf(0, 10)), rows, fields()).associate { it.value to it.count }

        assertEquals(mapOf(Kind.USER to 1, Kind.SYSTEM to 2, Kind.HIDDEN to 1), kinds)
        assertEquals(mapOf(0 to 1, 10 to 1), users)
    }

    @Test
    fun `known values are listed even with no rows, and values only rows have follow, most first`() {
        val tags =
            FilterField<String, String>(
                id = FieldId("tag"),
                label = 0,
                facet = { setOf(it) },
                stored = StoredForm.Text,
                valueLabel = { it },
                known = listOf("pinned"),
            )

        assertEquals(
            listOf("pinned" to 0, "b" to 2, "a" to 1, "c" to 1),
            tags.options(listOf("a", "b", "b", "c")).map { it.value to it.count },
        )
    }

    @Test
    fun `toggling adds a value under the chosen operator, and taking the last away drops the clause`() {
        val added = ListFilter.None.toggled(kindId, "system", Operator.IS_NOT)
        assertEquals(filterOf(kindId to Clause(Operator.IS_NOT, setOf("system"))), added)

        val widened = added.toggled(kindId, "hidden", Operator.IS)
        assertEquals(filterOf(kindId to Clause(Operator.IS_NOT, setOf("system", "hidden"))), widened)

        assertEquals(
            ListFilter.None,
            widened.toggled(kindId, "system", Operator.IS).toggled(kindId, "hidden", Operator.IS),
        )
    }

    @Test
    fun `changing the operator keeps the values`() {
        val filter = filterOf(kindId to Clause(Operator.IS, setOf("system")))

        assertEquals(
            filterOf(kindId to Clause(Operator.IS_NOT, setOf("system"))),
            filter.withOperator(kindId, Operator.IS_NOT),
        )
    }

    @Test
    fun `a filter survives storage, values with separators included`() {
        val filter =
            filterOf(
                kindId to Clause(Operator.IS_NOT, setOf("system", "hidden")),
                FieldId("tag") to Clause(Operator.IS, setOf("a\tb", "c\nd", "back\\slash", "")),
            )

        assertEquals(filter, ListFilter.decode(filter.encode(), defaults = ListFilter.None))
    }

    @Test
    fun `a cleared filter is stored as cleared, not as the defaults`() {
        val defaults = filterOf(kindId to Clause(Operator.IS_NOT, setOf("system")))

        assertEquals(ListFilter.None, ListFilter.decode(ListFilter.None.encode(), defaults))
    }

    @Test
    fun `nothing stored, or nothing readable, gives the defaults`() {
        val defaults = filterOf(kindId to Clause(Operator.IS_NOT, setOf("system")))

        assertEquals(defaults, ListFilter.decode(null, defaults))
        assertEquals(defaults, ListFilter.decode("system", defaults))
        assertEquals(defaults, ListFilter.decode("v1\nkind\tmaybe\tsystem", defaults))
        assertEquals(defaults, ListFilter.decode("v1\nkind\tis", defaults))
        assertEquals(defaults, ListFilter.decode("v1\nkind\tis\ta\\q", defaults))
        assertEquals(defaults, ListFilter.decode("v1\nkind\tis\ta\nkind\tis\tb", defaults))
    }

    @Test
    fun `a stored user who is gone is dropped, and a clause left empty goes with them`() {
        val stored =
            filterOf(
                userId to Clause(Operator.IS, setOf("10")),
                kindId to Clause(Operator.IS, setOf("user", "gone")),
            )

        assertEquals(
            filterOf(kindId to Clause(Operator.IS, setOf("user"))),
            stored.within(fields(present = setOf(0))),
        )
    }

    @Test
    fun `a clause on a field the list no longer has is dropped`() {
        val stored = filterOf(FieldId("state") to Clause(Operator.IS, setOf("on")))

        assertEquals(ListFilter.None, stored.within(fields()))
    }

    private data class Wrapped(val label: String, val row: Row)

    @Test
    fun `a field read off a row that carries another row filters and counts as the field itself`() {
        val wrapped = listOf(userApp, systemApp, hiddenSystemApp).map { Wrapped(it.kinds.toString(), it) }
        val onWrapped = kindField().on(Wrapped::row)
        val filter = filterOf(kindId to Clause(Operator.IS_NOT, setOf("system")))

        assertEquals(listOf(wrapped[0]), wrapped.filter { filter.matches(it, FilterFields(listOf(onWrapped))) })
        assertEquals(
            kindField().options(wrapped.map(Wrapped::row)),
            onWrapped.options(wrapped),
        )
        assertEquals(kindId, onWrapped.id)
    }

    @Test
    fun `defaults combine, and a default for a field the list lacks drops away`() {
        val kind = filterOf(kindId to Clause(Operator.IS_NOT, setOf("system")))
        val user = filterOf(userId to Clause(Operator.IS, setOf("0")))

        assertEquals(
            filterOf(kindId to kind.clauses.getValue(kindId), userId to user.clauses.getValue(userId)),
            kind + user,
        )
        assertEquals(kind, (kind + user).within(FilterFields(listOf(kindField()))))
    }
}
