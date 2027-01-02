package com.pdfmaster.core.domain

import java.net.IDN
import java.net.URLDecoder

/** Where a link of a document leads. Only what this class can describe is ever followed. */
sealed interface LinkTarget {
    /** A place in the same document. [y] is measured in points from the top of the page as displayed. */
    data class Page(val index: Int, val y: Float = 0f) : LinkTarget

    /**
     * An address outside the document. [uri] is what is opened, [name] the part that tells who is behind it. With
     * [disguised], the address holds something that can make it look like a different one.
     */
    data class Address(val kind: AddressKind, val uri: String, val name: String, val disguised: Boolean = false) : LinkTarget

    data class Blocked(val why: BlockedLink) : LinkTarget
}

enum class AddressKind { WEB, MAIL, PHONE }

enum class BlockedLink { SCRIPT, APP, OTHER_FILE, FORM, KIND, BROKEN }

/** Decides what a link address may do. Addresses come from documents that anyone can have written. */
object SafeLinks {
    private const val MAX = 4096
    private val SCHEME = Regex("^([A-Za-z][A-Za-z0-9+.-]*):")
    private val BARE = Regex("^(?:[\\p{L}\\p{N}-]+\\.)+[\\p{L}]{2,}(?:[:/?#].*)?$")
    private val MAIL = Regex("^[^\\s@<>()\",;:\\\\]+@[^\\s@<>()\",;:\\\\/]+$")
    private val MAIL_FIELDS = setOf("to", "cc", "bcc", "subject", "body")

    fun of(raw: String): LinkTarget {
        val a = raw.trim()
        if (a.isEmpty() || a.length > MAX || a.any { it.code < 0x20 || it.code in 0x7F..0x9F || it in HIDDEN }) return broken
        val scheme = SCHEME.find(a)?.groupValues?.get(1)?.lowercase()
        // “example.com:8080” also looks like a scheme.
        if (scheme == null || '.' in scheme) return when {
            MAIL.matches(a) -> mail("mailto:$a")
            BARE.matches(a) -> web("http://$a")
            // An address relative to one the document doesn't name, or the path of a file.
            else -> if ('/' in a || '\\' in a) LinkTarget.Blocked(BlockedLink.OTHER_FILE) else broken
        }
        return when (scheme) {
            "http", "https" -> web(a)
            "mailto" -> mail(a)
            "tel" -> a.substring(4).let { n -> if (n.matches(Regex("[+0-9()./ -]{2,32}"))) LinkTarget.Address(AddressKind.PHONE, "tel:" + n.filter { it.isDigit() || it == '+' }, n.trim()) else broken }
            "javascript", "vbscript", "data", "blob" -> LinkTarget.Blocked(BlockedLink.SCRIPT)
            "file", "content", "smb" -> LinkTarget.Blocked(BlockedLink.OTHER_FILE)
            "intent", "android-app", "market", "package" -> LinkTarget.Blocked(BlockedLink.APP)
            else -> LinkTarget.Blocked(BlockedLink.KIND)
        }
    }

    private val broken = LinkTarget.Blocked(BlockedLink.BROKEN)

    /** Characters that are invisible or turn the reading direction around. */
    private const val HIDDEN = "\u200B\u200C\u200D\u200E\u200F\u202A\u202B\u202C\u202D\u202E\u2060\u2066\u2067\u2068\u2069\uFEFF"

    private fun web(a: String): LinkTarget {
        val start = a.indexOf(':') + 1
        if (!a.startsWith("//", start)) return broken
        val rest = a.substring(start + 2)
        // Some programs read a backslash as a slash and would go somewhere else than the address shown.
        val end = rest.indexOfAny(charArrayOf('/', '?', '#')).let { if (it < 0) rest.length else it }
        val authority = rest.substring(0, end)
        if ('\\' in authority || authority.any { it.isWhitespace() }) return broken
        val place = authority.substringAfterLast('@')
        val host = if (place.startsWith("[")) place.substringBefore(']') + "]" else place.substringBefore(':')
        val port = place.removePrefix(host)
        if (host.isEmpty() || !port.matches(Regex("(:\\d{0,5})?"))) return broken
        val ascii = if (host.startsWith("[")) host.takeIf { it.matches(Regex("\\[[0-9A-Fa-f:.]+]")) } ?: return broken
        else runCatching { IDN.toASCII(host, IDN.ALLOW_UNASSIGNED) }.getOrNull()?.lowercase() ?: return broken
        if (!host.startsWith("[") && !ascii.matches(Regex("[a-z0-9._-]+")) || ascii.startsWith('.')) return broken
        // The name before an @ is not the website, and letters of other alphabets can imitate familiar names.
        val disguised = '@' in authority || ascii.split('.').any { it.startsWith("xn--") } || ascii.matches(Regex("[0-9.]+|0x.*|\\[.*"))
        val scheme = a.substring(0, start - 1).lowercase()
        return LinkTarget.Address(AddressKind.WEB, "$scheme://$ascii$port${rest.substring(end).replace(" ", "%20")}", ascii, disguised)
    }

    private fun mail(a: String): LinkTarget {
        val rest = a.substring(7)
        val fields = rest.substringAfter('?', "").split('&').filter { it.substringBefore('=').lowercase() in MAIL_FIELDS && '=' in it }
        val to = (rest.substringBefore('?').split(',') + fields.filter { it.startsWith("to=", true) }.flatMap { it.substring(3).split(',') }).map { decode(it).trim() }.filter { it.isNotEmpty() }
        if (to.isEmpty() || to.any { !MAIL.matches(it) }) return broken
        // Anything else, such as an attachment, is left out.
        val kept = fields.filterNot { it.startsWith("to=", true) }
        val hidden = kept.any { it.startsWith("cc=", true) || it.startsWith("bcc=", true) }
        return LinkTarget.Address(AddressKind.MAIL, "mailto:" + to.joinToString(",") { it.replace("%", "%25").replace("?", "%3F").replace("&", "%26") } + (if (kept.isEmpty()) "" else "?" + kept.joinToString("&").replace(" ", "%20")), to.joinToString(", "), hidden)
    }

    private fun decode(s: String) = runCatching { URLDecoder.decode(s.replace("+", "%2B"), "UTF-8") }.getOrDefault(s)
}
