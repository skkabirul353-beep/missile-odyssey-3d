package com.pdfmaster.core.domain

/** Immutable undo/redo history. */
data class History<T>(
    val present: T,
    private val past: List<T> = emptyList(),
    private val future: List<T> = emptyList(),
    private val limit: Int = 100,
) {
    val canUndo: Boolean get() = past.isNotEmpty()
    val canRedo: Boolean get() = future.isNotEmpty()

    fun push(next: T): History<T> =
        if (next == present) this else copy(present = next, past = (past + present).takeLast(limit), future = emptyList())

    fun undo(): History<T> =
        if (!canUndo) this else copy(present = past.last(), past = past.dropLast(1), future = listOf(present) + future)

    fun redo(): History<T> =
        if (!canRedo) this else copy(present = future.first(), past = past + present, future = future.drop(1))
}
