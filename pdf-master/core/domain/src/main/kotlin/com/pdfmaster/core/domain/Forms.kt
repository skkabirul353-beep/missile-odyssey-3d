package com.pdfmaster.core.domain

enum class FieldKind { TEXT, CHECK, RADIO, CHOICE, LIST }

/** [value] is what the document stores, [label] what people read. */
data class FieldOption(val value: String, val label: String)

/** One of the places where a field is seen. [option] is the value this place stands for, in groups of buttons. */
data class FieldPlace(val page: Int, val rect: RectPt, val option: String? = null)

/** A field of a PDF form as its author defined it. */
data class FormField(
    /** Full name, unique within the document. */
    val name: String,
    val label: String,
    val kind: FieldKind,
    /** Text: at most one entry. Others: the values that are chosen. */
    val values: List<String>,
    val places: List<FieldPlace>,
    val options: List<FieldOption> = emptyList(),
    val multiline: Boolean = false,
    /** Most characters allowed, 0 for no limit. */
    val maxLength: Int = 0,
    /** A dropdown that also takes other text. */
    val custom: Boolean = false,
    /** A list where several entries can be chosen. */
    val multiple: Boolean = false,
    /** Whether a choice can be taken back. */
    val canClear: Boolean = true,
    val readOnly: Boolean = false,
    val required: Boolean = false,
) {
    val page: Int get() = places.minOf { it.page }

    /** [values] in words, for people. */
    fun shown(values: List<String>): String = values.joinToString(", ") { v -> options.firstOrNull { it.value == v }?.label ?: v }
}

/** XFA is a second, proprietary form format inside a PDF. */
enum class XfaForm { NONE, WITH_FIELDS, ONLY }

data class FormInfo(
    val fields: List<FormField>,
    val xfa: XfaForm = XfaForm.NONE,
    val signed: Boolean = false,
    /** The form has scripts of its own, such as sums or date formats, which this app doesn't run. */
    val scripts: Boolean = false,
    /** Visible fields this app can't fill, such as signature or password fields. Plain buttons don't count. */
    val unsupported: Int = 0,
)

object FormRules {
    const val MAX_TEXT = 20_000

    /** What is wrong with a value, or null when the field can take it. */
    fun problem(f: FormField, values: List<String>): String? = when {
        f.readOnly -> "This field can’t be changed"
        f.kind == FieldKind.TEXT -> {
            val t = values.firstOrNull().orEmpty()
            val n = t.codePointCount(0, t.length)
            if (f.maxLength > 0 && n > f.maxLength) "At most ${f.maxLength} characters" else if (n > MAX_TEXT) "This text is too long" else null
        }
        values.isEmpty() -> if (f.canClear) null else "Choose an option"
        values.size > 1 && !f.multiple -> "Choose only one option"
        values.any { v -> f.options.none { it.value == v } } && !(f.custom && values.size == 1 && values[0].length <= MAX_TEXT) -> "Choose one of the options"
        else -> null
    }

    /** Required fields that are still empty. */
    fun missing(fields: List<FormField>, values: Map<String, List<String>>): List<FormField> =
        fields.filter { f -> f.required && !f.readOnly && (values[f.name] ?: f.values).none { it.isNotBlank() } }

    /** Only what really differs from the document. */
    fun changes(fields: List<FormField>, values: Map<String, List<String>>): Map<String, List<String>> =
        values.filter { (n, v) -> fields.firstOrNull { it.name == n }?.let { f -> f.values.filter { it.isNotEmpty() } != v.filter { it.isNotEmpty() } } == true }
}
