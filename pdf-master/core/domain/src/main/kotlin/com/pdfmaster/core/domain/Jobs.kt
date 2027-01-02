package com.pdfmaster.core.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

val AppJson: Json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    classDiscriminator = "type"
}

/** An app-private, readable file. Engines never write to a source. */
@Serializable
data class SourceFile(val path: String, val name: String)

/** One page of an assembled document. */
@Serializable
sealed interface PageRef {
    /** Extra clockwise rotation in degrees. */
    val rotation: Int

    @Serializable
    @SerialName("source")
    data class Source(val source: Int, val page: Int, override val rotation: Int = 0) : PageRef

    @Serializable
    @SerialName("blank")
    data class Blank(val size: SizePt, override val rotation: Int = 0) : PageRef
}

@Serializable
enum class ImageFilter { NONE, GRAYSCALE, BLACK_WHITE, DOCUMENT }

/** Corner points as fractions (0..1) of the upright picture: top-left, top-right, bottom-right, bottom-left. */
@Serializable
data class Quad(val tl: PointPt, val tr: PointPt, val br: PointPt, val bl: PointPt) {
    val points: List<PointPt> get() = listOf(tl, tr, br, bl)
    val isFull: Boolean get() = this == FULL

    companion object {
        val FULL = Quad(PointPt(0f, 0f), PointPt(1f, 0f), PointPt(1f, 1f), PointPt(0f, 1f))
        fun of(p: List<PointPt>) = Quad(p[0], p[1], p[2], p[3])
    }
}

@Serializable
data class ImageEdits(
    /** Crop rectangle as fractions of the upright picture. */
    val crop: RectPt = FULL_CROP,
    /** Perspective correction; takes precedence over [crop]. */
    val quad: Quad? = null,
    val rotation: Int = 0,
    val filter: ImageFilter = ImageFilter.NONE,
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    /** Scale of the pixel dimensions, 0.1..1. */
    val scale: Float = 1f,
) {
    val isIdentity: Boolean get() = this == NONE

    companion object {
        val FULL_CROP = RectPt(0f, 0f, 1f, 1f)
        val NONE = ImageEdits()
    }
}

@Serializable
data class ImageItem(
    val id: String,
    val path: String,
    val name: String,
    /** Upright pixel size (EXIF orientation applied). */
    val width: Int,
    val height: Int,
    val bytes: Long,
    val edits: ImageEdits = ImageEdits.NONE,
) {
    /** Size in pixels after crop/perspective, scaling and rotation. */
    fun editedSize(): Pair<Int, Int> {
        val q = edits.quad
        val (w, h) = if (q != null) {
            fun d(a: PointPt, b: PointPt) = kotlin.math.hypot((a.x - b.x) * width, (a.y - b.y) * height)
            maxOf(d(q.tl, q.tr), d(q.bl, q.br)) to maxOf(d(q.tl, q.bl), d(q.tr, q.br))
        } else {
            edits.crop.width * width to edits.crop.height * height
        }
        val sw = (w * edits.scale).toInt().coerceAtLeast(1)
        val sh = (h * edits.scale).toInt().coerceAtLeast(1)
        return if (normalizeRotation(edits.rotation) % 180 == 0) sw to sh else sh to sw
    }
}

@Serializable
data class ImagePdfSettings(
    /** Null makes every page exactly as large as its picture. */
    val paper: PaperSize? = PaperSize.A4,
    val orientation: Orientation = Orientation.PORTRAIT,
    /** Turn the page to match each picture's shape. */
    val autoOrientation: Boolean = false,
    val margins: Margins = Margins.all(0f),
    val scaleMode: ScaleMode = ScaleMode.FIT,
    val hAlign: HAlign = HAlign.CENTER,
    val vAlign: VAlign = VAlign.CENTER,
    val background: Int = 0xFFFFFFFF.toInt(),
    /** JPEG quality 10..100. */
    val quality: Int = 88,
    /** Longest picture side in pixels; 0 keeps the original resolution. */
    val maxSide: Int = 0,
    /** Embeds untouched JPEG files without re-encoding them. */
    val keepOriginalJpeg: Boolean = true,
)

@Serializable
enum class ImageFormat(val ext: String, val mime: String) {
    JPG("jpg", "image/jpeg"), JPEG("jpeg", "image/jpeg"), PNG("png", "image/png")
}

@Serializable
data class CompressionSettings(val dpi: Int, val quality: Int) {
    companion object {
        val LOW = CompressionSettings(200, 85)
        val MEDIUM = CompressionSettings(150, 70)
        val HIGH = CompressionSettings(96, 50)
    }
}

@Serializable
data class PermissionSettings(
    val print: Boolean = true,
    val copy: Boolean = true,
    val modify: Boolean = true,
    val annotate: Boolean = true,
    /** Filling in forms. Null means the same as [annotate]. */
    val fill: Boolean? = null,
) {
    val isUnrestricted: Boolean get() = print && copy && modify && annotate
}

@Serializable
data class MetadataValues(
    val title: String = "",
    val author: String = "",
    val subject: String = "",
    val keywords: String = "",
    val creator: String = "",
    val producer: String = "",
)

@Serializable
data class NamedPages(val name: String, val pages: List<Int>)

/** Complete, serialisable description of a piece of work. Passwords are never part of a spec. */
@Serializable
sealed interface JobSpec {
    /** File name without extension. */
    val outputName: String

    @Serializable @SerialName("assemble")
    data class Assemble(val sources: List<SourceFile>, val pages: List<PageRef>, override val outputName: String) : JobSpec

    @Serializable @SerialName("split")
    data class Split(val source: SourceFile, val parts: List<NamedPages>, override val outputName: String) : JobSpec

    @Serializable @SerialName("nup")
    data class Nup(val source: SourceFile, val pages: List<Int>, val settings: NupSettings, override val outputName: String) : JobSpec

    @Serializable @SerialName("booklet")
    data class Booklet(val source: SourceFile, val pages: List<Int>, val settings: BookletSettings, override val outputName: String) : JobSpec

    @Serializable @SerialName("imagesToPdf")
    data class ImagesToPdf(
        val images: List<ImageItem>,
        val settings: ImagePdfSettings,
        override val outputName: String,
        /** When not empty, an invisible OCR text layer is added in these languages. */
        val ocrLanguages: List<String> = emptyList(),
    ) : JobSpec

    @Serializable @SerialName("cards")
    data class Cards(val images: List<ImageItem>, val settings: CardSheetSettings, override val outputName: String) : JobSpec

    @Serializable @SerialName("annotate")
    data class Annotate(
        val source: SourceFile,
        val overlays: Map<Int, List<OverlayElement>>,
        override val outputName: String,
        /** Saves marks, drawings and text as annotations that can be changed later, instead of drawing them into the page. */
        val editable: Boolean = false,
        /** [overlays] includes the editable annotations the document already had. Those missing from it are removed. */
        val lifted: Boolean = false,
    ) : JobSpec

    @Serializable @SerialName("stamp")
    data class Stamp(
        val source: SourceFile,
        /** Null means every page, which lets one setting apply to documents of any length in a batch. */
        val pages: List<Int>?,
        val watermark: WatermarkSettings? = null,
        val numbers: PageNumberSettings? = null,
        val headerFooter: HeaderFooterSettings? = null,
        val dateText: String = "",
        override val outputName: String,
    ) : JobSpec

    @Serializable @SerialName("compress")
    data class Compress(val source: SourceFile, val settings: CompressionSettings, override val outputName: String) : JobSpec

    @Serializable @SerialName("pdfToImages")
    data class PdfToImages(
        val source: SourceFile,
        val pages: List<Int>?,
        val format: ImageFormat,
        val dpi: Int,
        val quality: Int,
        val zip: Boolean,
        override val outputName: String,
    ) : JobSpec

    @Serializable @SerialName("searchable")
    data class SearchablePdf(
        val source: SourceFile,
        val languages: List<String>,
        val skipPagesWithText: Boolean,
        override val outputName: String,
    ) : JobSpec

    @Serializable @SerialName("extractText")
    data class ExtractText(
        val source: SourceFile,
        val pages: List<Int>?,
        /** Languages used for pages without embedded text; empty disables OCR. */
        val languages: List<String>,
        override val outputName: String,
    ) : JobSpec

    @Serializable @SerialName("imagesToText")
    data class ImagesToText(val images: List<ImageItem>, val languages: List<String>, override val outputName: String) : JobSpec

    /** [secretId] refers to passwords held only in memory. */
    @Serializable @SerialName("protect")
    data class Protect(
        val source: SourceFile,
        val secretId: String,
        val permissions: PermissionSettings,
        override val outputName: String,
    ) : JobSpec

    /** The source is the decrypted working copy created after the user supplied the password. */
    @Serializable @SerialName("unlock")
    data class Unlock(val source: SourceFile, override val outputName: String) : JobSpec

    @Serializable @SerialName("metadata")
    data class Metadata(val source: SourceFile, val values: MetadataValues, override val outputName: String) : JobSpec

    /** [frames] holds the visible part of each cropped page as fractions of the page as displayed. Other pages stay whole. */
    @Serializable @SerialName("crop")
    data class Crop(val source: SourceFile, val frames: Map<Int, RectPt>, override val outputName: String) : JobSpec

    @Serializable @SerialName("grayscale")
    data class Grayscale(val source: SourceFile, override val outputName: String) : JobSpec

    /** Reads a damaged file as far as possible and writes a clean one. */
    @Serializable @SerialName("repair")
    data class Repair(val source: SourceFile, override val outputName: String) : JobSpec

    /** [values] holds the changed fields by full name. With [flatten] the form becomes ordinary page content. */
    @Serializable @SerialName("fillForm")
    data class FillForm(val source: SourceFile, val values: Map<String, List<String>>, val flatten: Boolean, override val outputName: String) : JobSpec
}

@Serializable
data class OutputFile(val path: String, val name: String, val mime: String, val bytes: Long, val pages: Int = 0)

@Serializable
data class JobResult(
    val outputs: List<OutputFile>,
    /** Plain-language remarks, e.g. why a file did not get smaller. */
    val notes: List<String> = emptyList(),
    val originalBytes: Long = 0,
    /** Where the original can be read for a comparison. It may have been removed since. */
    val originalPath: String? = null,
)

data class Secrets(val openPassword: String, val ownerPassword: String)

/**
 * Protection of a source document that its edited copies must keep. Lives in memory only. [session] is the password the
 * user may go on working with, because an owner password the user doesn't know must not give them more rights.
 */
class Protection(val secrets: Secrets, val permissions: PermissionSettings, val note: String, val session: String)

enum class ErrorCode {
    UNSUPPORTED_FORMAT, CORRUPTED, EMPTY_FILE, PASSWORD_REQUIRED, WRONG_PASSWORD, ACCESS_DENIED, SOURCE_MISSING,
    PERMISSION_RESTRICTED, LOW_STORAGE, OUT_OF_MEMORY, IMAGE_FAILED, UNSUPPORTED_FEATURE, OCR_LANGUAGE_MISSING,
    OCR_FAILED, VALIDATION_FAILED, INVALID_SETTINGS, SECRET_EXPIRED, INTERRUPTED, PROCESSING_FAILED,
}

/** [detail] is shown to users, so it must never contain document content or technical traces. */
class PdfMasterException(val code: ErrorCode, val detail: String? = null, cause: Throwable? = null) :
    Exception(code.name, cause)

/** Hooks an engine uses while working. [checkCancelled] throws CancellationException. */
class JobContext(
    val outputDir: java.io.File,
    val tempDir: java.io.File,
    /** Survives an interrupted run, so long OCR jobs can resume. */
    val checkpointDir: java.io.File,
    val secrets: Secrets? = null,
    val checkCancelled: () -> Unit = {},
    val progress: (done: Int, total: Int) -> Unit = { _, _ -> },
    /** When set, every PDF this job creates is encrypted again before anyone can see it. */
    val protection: Protection? = null,
)

interface DocumentProcessor {
    fun run(spec: JobSpec, ctx: JobContext): JobResult
}

data class DocumentPermissions(
    val modify: Boolean = true,
    val assemble: Boolean = true,
    val extract: Boolean = true,
    val annotate: Boolean = true,
    val print: Boolean = true,
    val fill: Boolean = true,
) {
    companion object {
        val ALL = DocumentPermissions()
    }
}

data class DocumentInfo(
    val pageCount: Int,
    val encrypted: Boolean,
    val encryption: String?,
    val ownerAccess: Boolean,
    val permissions: DocumentPermissions,
    val signed: Boolean,
    val version: String,
    val metadata: MetadataValues,
    val created: String?,
    val modified: String?,
    /** What the author allows readers without the owner password. */
    val declared: PermissionSettings = PermissionSettings(),
)
