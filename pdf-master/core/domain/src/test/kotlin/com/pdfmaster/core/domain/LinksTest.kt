package com.pdfmaster.core.domain

import com.pdfmaster.core.domain.AddressKind.MAIL
import com.pdfmaster.core.domain.AddressKind.PHONE
import com.pdfmaster.core.domain.AddressKind.WEB
import org.junit.Assert.assertEquals
import org.junit.Test

class LinksTest {
    private fun address(raw: String) = SafeLinks.of(raw) as? LinkTarget.Address ?: error("$raw: ${SafeLinks.of(raw)}")
    private fun blocked(why: BlockedLink, vararg raw: String) = raw.forEach { assertEquals(it, LinkTarget.Blocked(why), SafeLinks.of(it)) }

    @Test fun webAddresses() {
        assertEquals(LinkTarget.Address(WEB, "https://example.com/a?b=c#d", "example.com"), address("https://example.com/a?b=c#d"))
        assertEquals("http://www.example.com/page", address("www.example.com/page").uri)
        assertEquals("http://example.com:8080/x", address("example.com:8080/x").uri)
        assertEquals(LinkTarget.Address(WEB, "https://example.com/Path%20one", "example.com"), address(" HTTPS://Example.COM/Path one "))
    }

    @Test fun theRealHostIsNamed() {
        address("https://www.bank.com@evil.example/login").let { assertEquals("evil.example", it.name); assertEquals(true, it.disguised); assertEquals("https://evil.example/login", it.uri) }
        address("https://аррӏе.com/").let { assertEquals(true, it.name.startsWith("xn--")); assertEquals(true, it.disguised) }
        assertEquals(true, address("http://3232235777/").disguised)
        assertEquals(true, address("http://192.168.1.1/admin").disguised)
        assertEquals("evil.example", address("https://evil.example?https://bank.com/").name)
    }

    @Test fun mailAndPhone() {
        assertEquals(LinkTarget.Address(MAIL, "mailto:a@example.com", "a@example.com"), address("mailto:a@example.com"))
        assertEquals("mailto:a@example.com", address("a@example.com").uri)
        assertEquals("mailto:a@example.com,b@example.com?subject=Hello%20there", address("mailto:a@example.com?subject=Hello there&attach=/sdcard/x&to=b%40example.com").uri)
        assertEquals(true, address("mailto:a@example.com?bcc=spy@example.com").disguised)
        assertEquals(LinkTarget.Address(PHONE, "tel:+14155550132", "+1 (415) 555-0132"), address("tel:+1 (415) 555-0132"))
    }

    @Test fun unsafeAddressesAreNeverOpened() {
        blocked(BlockedLink.SCRIPT, "javascript:alert(1)", "JavaScript:alert(1)", "data:text/html,x", "vbscript:x")
        blocked(BlockedLink.OTHER_FILE, "file:///sdcard/secret.txt", "content://contacts/people", "../other.pdf", "C:\\x\\y.exe".substring(2))
        blocked(BlockedLink.APP, "intent://scan/#Intent;scheme=zxing;end", "market://details?id=x", "android-app://x")
        blocked(BlockedLink.KIND, "ftp://example.com/", "fb://profile", "sms:123", "about:blank")
        blocked(BlockedLink.BROKEN, "", "   ", "https:", "https://", "https:///x", "http:example.com", "https://a b/", "https://good.com\\@evil.com/", "https://x.com/\u202Egnp.exe", "https://x.com/\nevil", "https://" + "a".repeat(5000), "mailto:", "mailto:nobody", "tel:*#06#", "tel:", "justaword", "https://x:99999999/", "http://[zz]/")
    }
}
