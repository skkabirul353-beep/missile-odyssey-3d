package com.pdfmaster.core.engine

import com.pdfmaster.core.domain.BlockedLink
import com.pdfmaster.core.domain.LinkTarget
import com.pdfmaster.core.domain.PageTransform
import com.pdfmaster.core.domain.SafeLinks
import com.tom_roush.pdfbox.cos.COSBase
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.interactive.action.PDAction
import com.tom_roush.pdfbox.pdmodel.interactive.action.PDActionGoTo
import com.tom_roush.pdfbox.pdmodel.interactive.action.PDActionNamed
import com.tom_roush.pdfbox.pdmodel.interactive.action.PDActionURI
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDDestination
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDNamedDestination
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageDestination
import java.util.IdentityHashMap

/**
 * Reads what links do in full: the exact place on the page they lead to, and the kind of action when it is one that is
 * not followed. Actions are only read here, never carried out.
 */
internal class LinkReader(private val doc: PDDocument) {
    private val pages: List<PDPage> = doc.pages.toList()
    private val index = IdentityHashMap<COSBase, Int>().also { m -> pages.forEachIndexed { i, p -> m[p.cosObject] = i } }

    fun read(checkCancelled: () -> Unit): Map<Int, List<PageLink>> {
        val out = HashMap<Int, List<PageLink>>()
        var total = 0
        pages.forEachIndexed { i, page ->
            checkCancelled()
            if (total >= MAX) return out
            val found = ArrayList<PageLink>()
            for (a in runCatching { page.annotations }.getOrNull().orEmpty()) {
                val link = a as? PDAnnotationLink ?: continue
                val r = runCatching { link.rectangle }.getOrNull() ?: continue
                val target = runCatching { target(link, i) }.getOrDefault(LinkTarget.Blocked(BlockedLink.BROKEN))
                found += PageLink(listOf(PageTransform.userRectToDisplayed(page.box, r.lowerLeftX, r.lowerLeftY, r.upperRightX, r.upperRightY)), target)
                if (++total >= MAX) break
            }
            if (found.isNotEmpty()) out[i] = found
        }
        return out
    }

    private fun target(link: PDAnnotationLink, page: Int): LinkTarget {
        link.destination?.let { return place(it) }
        return action(link.action ?: return LinkTarget.Blocked(BlockedLink.BROKEN), page)
    }

    private fun action(a: PDAction, page: Int): LinkTarget = when (a) {
        is PDActionURI -> SafeLinks.of(a.uri.orEmpty())
        is PDActionGoTo -> a.destination?.let { place(it) } ?: LinkTarget.Blocked(BlockedLink.BROKEN)
        is PDActionNamed -> when (a.n) {
            "NextPage" -> LinkTarget.Page((page + 1).coerceAtMost(pages.size - 1))
            "PrevPage" -> LinkTarget.Page((page - 1).coerceAtLeast(0))
            "FirstPage" -> LinkTarget.Page(0)
            "LastPage" -> LinkTarget.Page(pages.size - 1)
            else -> LinkTarget.Blocked(BlockedLink.KIND)
        }
        else -> LinkTarget.Blocked(
            when (a.subType) {
                "JavaScript", "Rendition", "RichMediaExecute" -> BlockedLink.SCRIPT
                "Launch" -> BlockedLink.APP
                "GoToR", "GoToE" -> BlockedLink.OTHER_FILE
                "SubmitForm", "ResetForm", "ImportData" -> BlockedLink.FORM
                else -> BlockedLink.KIND
            },
        )
    }

    private fun place(d: PDDestination): LinkTarget {
        val to = when (d) {
            is PDPageDestination -> d
            is PDNamedDestination -> doc.documentCatalog.findNamedDestinationPage(d)
            else -> null
        } ?: return LinkTarget.Blocked(BlockedLink.BROKEN)
        val i = to.page?.let { index[it.cosObject] } ?: to.pageNumber
        if (i !in pages.indices) return LinkTarget.Blocked(BlockedLink.BROKEN)
        return LinkTarget.Page(i, top(to, pages[i]))
    }

    /** Distance of the place from the top of the page as displayed; 0 when the destination names the whole page. */
    private fun top(d: PDPageDestination, page: PDPage): Float {
        val a = d.cosObject
        fun number(i: Int) = (if (i < a.size()) a.getObject(i) as? com.tom_roush.pdfbox.cos.COSNumber else null)?.floatValue()
        val (left, top) = when ((a.getObject(1) as? COSName)?.name) {
            "XYZ" -> number(2) to number(3)
            "FitH", "FitBH" -> null to number(2)
            "FitR" -> number(2) to number(5)
            else -> null to null
        }
        val b = page.box
        val y = when (b.rotation) {
            90 -> left?.let { it - b.x }
            180 -> top?.let { it - b.y }
            270 -> left?.let { b.x + b.width - it }
            else -> top?.let { b.y + b.height - it }
        } ?: return 0f
        return if (y > 0f && y < b.displayed.height) y else 0f
    }

    private companion object { const val MAX = 20_000 }
}
