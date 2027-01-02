package com.pdfmaster.core.domain

import kotlinx.serialization.Serializable

@Serializable
data class OrganizerPage(val id: Long, val ref: PageRef)

/** Page-list state of the organizer and merge tools. All operations return new values, which makes undo trivial. */
@Serializable
data class PageList(val pages: List<OrganizerPage>, private val nextId: Long) {
    val size: Int get() = pages.size

    fun move(from: Int, to: Int): PageList {
        if (from !in pages.indices || to !in pages.indices || from == to) return this
        return copy(pages = pages.toMutableList().apply { add(to, removeAt(from)) })
    }

    /** Moves all [ids], keeping their relative order, so that the first one ends up at [position]. */
    fun moveAll(ids: Set<Long>, position: Int): PageList {
        val (moving, rest) = pages.partition { it.id in ids }
        if (moving.isEmpty()) return this
        val at = position.coerceIn(0, rest.size)
        return copy(pages = rest.take(at) + moving + rest.drop(at))
    }

    fun delete(ids: Set<Long>): PageList = copy(pages = pages.filterNot { it.id in ids })

    fun duplicate(ids: Set<Long>): PageList {
        var n = nextId
        return PageList(pages.flatMap { if (it.id in ids) listOf(it, it.copy(id = n++)) else listOf(it) }, n)
    }

    fun rotate(ids: Set<Long>, degrees: Int): PageList = copy(
        pages = pages.map { if (it.id in ids) it.copy(ref = it.ref.rotated(degrees)) else it },
    )

    fun reverse(): PageList = copy(pages = pages.asReversed().toList())

    fun insert(at: Int, refs: List<PageRef>): PageList {
        var n = nextId
        val add = refs.map { OrganizerPage(n++, it) }
        val i = at.coerceIn(0, pages.size)
        return PageList(pages.take(i) + add + pages.drop(i), n)
    }

    fun replace(id: Long, refs: List<PageRef>): PageList {
        val i = pages.indexOfFirst { it.id == id }
        return if (i < 0) this else insert(i, refs).delete(setOf(id))
    }

    fun refs(ids: Set<Long>? = null): List<PageRef> = pages.filter { ids == null || it.id in ids }.map { it.ref }

    companion object {
        fun of(refs: List<PageRef>) = PageList(refs.mapIndexed { i, r -> OrganizerPage(i.toLong(), r) }, refs.size.toLong())
        fun ofSource(source: Int, pageCount: Int) = of(List(pageCount) { PageRef.Source(source, it) })
    }
}

fun PageRef.rotated(degrees: Int): PageRef = when (this) {
    is PageRef.Source -> copy(rotation = normalizeRotation(rotation + degrees))
    is PageRef.Blank -> copy(rotation = normalizeRotation(rotation + degrees))
}

// ------------------------------------------------------------ saved projects

@Serializable
enum class ProjectKind(val label: String) { ORGANIZE("Organize pages"), ANNOTATE("Annotate"), IMAGES("Images to PDF"), SCAN("Scan"), CARDS("ID card layout") }

@Serializable
data class OrganizeState(val sources: List<SourceFile>, val list: PageList, val outputName: String)

@Serializable
data class AnnotateState(
    val source: SourceFile,
    val overlays: Map<Int, List<OverlayElement>>,
    val currentPage: Int,
    val outputName: String,
    /** [overlays] includes the annotations that were in the document. False in projects of older versions. */
    val lifted: Boolean = false,
    val editable: Boolean = true,
)

@Serializable
data class ImagesState(
    val images: List<ImageItem>,
    val settings: ImagePdfSettings,
    val outputName: String,
    val cards: CardSheetSettings? = null,
)
