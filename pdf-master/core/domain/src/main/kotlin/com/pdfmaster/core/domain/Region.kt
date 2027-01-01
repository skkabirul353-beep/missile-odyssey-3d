package com.pdfmaster.core.domain

import java.util.Locale
import kotlin.math.roundToInt

/** Paper and units people expect in their region. Lengths are always stored in points. */
class Region(country: String) {
    private val inches = country.uppercase(Locale.ROOT) in INCH_COUNTRIES

    /** The paper that printers in this region are loaded with. */
    val paper: PaperSize = if (country.uppercase(Locale.ROOT) in LETTER_COUNTRIES) PaperSize.LETTER else PaperSize.A4
    val unit: String = if (inches) "in" else "mm"
    private val perUnit = if (inches) Units.POINTS_PER_INCH else Units.POINTS_PER_INCH / Units.MM_PER_INCH

    /** Distance between two slider positions, in this region's unit. */
    val step: Float = if (inches) 0.05f else 0.5f

    fun fromPt(pt: Float): Float = pt / perUnit
    fun toPt(value: Float): Float = value * perUnit

    fun number(pt: Float): String {
        val digits = if (inches) 100 else 10
        return ((fromPt(pt) * digits).roundToInt() / digits.toFloat()).toString().removeSuffix(".0")
    }

    fun text(pt: Float): String = "${number(pt)} $unit"
    fun text(widthPt: Float, heightPt: Float): String = "${number(widthPt)} × ${number(heightPt)} $unit"

    /** Reads what somebody typed. Null when it is not a number or outside the limits. */
    fun parse(text: String, minPt: Float, maxPt: Float): Float? =
        text.trim().replace(',', '.').toFloatOrNull()?.let(::toPt)?.takeIf { it in minPt - 0.5f..maxPt + 0.5f }?.coerceIn(minPt, maxPt)

    companion object {
        private val INCH_COUNTRIES = setOf("US", "LR")

        /** Territories that print on US Letter, according to Unicode CLDR. */
        private val LETTER_COUNTRIES = setOf("BZ", "CA", "CL", "CO", "CR", "GT", "MX", "NI", "PA", "PH", "PR", "SV", "US", "VE")
        val current: Region get() = Region(Locale.getDefault().country)
    }
}
