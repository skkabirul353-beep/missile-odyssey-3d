package com.pdfmaster.docs.ui.tools

import androidx.activity.compose.LocalActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.pdfmaster.core.domain.Margins
import com.pdfmaster.core.domain.Orientation
import com.pdfmaster.core.domain.PrintPlanner
import com.pdfmaster.core.domain.PrintScale
import com.pdfmaster.core.domain.Region
import com.pdfmaster.docs.ui.ToolViewModel
import com.pdfmaster.docs.ui.components.ChoiceRow
import com.pdfmaster.docs.ui.components.Notice
import com.pdfmaster.docs.ui.components.PreviewPager
import com.pdfmaster.docs.ui.components.ToolTab
import com.pdfmaster.docs.ui.icons.Ic
import com.pdfmaster.docs.work.Printing

/** What Android's print window doesn't offer. Everything about the printer itself is chosen there. */
@Composable
fun PrintScreen(vm: ToolViewModel) = DocGate(vm, { it.print }) { doc, sizes ->
    val activity = LocalActivity.current
    val context = LocalContext.current
    val can = remember { Printing.available(context) }
    var scale by rememberSaveable { mutableStateOf(PrintScale.FIT) }
    val paper = Region.current.paper
    val sheet = paper.oriented(if (PrintPlanner.isLandscape(sizes)) Orientation.LANDSCAPE else Orientation.PORTRAIT)
    val plans = remember(scale, sizes, sheet) { PrintPlanner.plan(sizes, sheet, Margins.all(18f), scale) }
    PdfToolScaffold(
        vm, doc, if (can) "Printer, copies, pages and color come next" else "This device can’t print", "Print…", can && activity != null, { activity?.let { vm.print(it, doc, sizes, scale) } },
        listOf(
            ToolTab("Size", Ic.Print) {
                ChoiceRow(PrintScale.entries, scale, { if (it == PrintScale.FIT) "Fit to paper" else "Actual size" }, { scale = it })
                Text(
                    if (scale == PrintScale.FIT) "Every page fills the paper without being cut off." else "Pages keep their true size. Parts that are larger than the paper are cut off.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text("The next window is Android’s own. It shows your printers, or saves a PDF, and offers what the chosen printer can do. The preview here uses ${paper.label}.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (doc.wasEncrypted) Notice("This document is protected. The printer, or an app that prints, gets its pages without the password.", warning = true)
            },
        ),
    ) {
        PreviewPager(plans.size, { plans[it].size.run { width / height } }, { "Sheet ${it + 1} of ${plans.size}" }) { i -> SheetPreview(plans[i], 0xFFFFFFFF.toInt(), emptyList(), null) { p, r -> SourcePage(doc.file, p, r) } }
    }
}
