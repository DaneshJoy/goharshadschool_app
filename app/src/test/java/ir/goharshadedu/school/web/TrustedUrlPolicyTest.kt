package ir.goharshadedu.school.web

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrustedUrlPolicyTest {

    private val policy = TrustedUrlPolicy()

    @Test
    fun trustedHttpsUrlLoadsInsideWebView() {
        assertEquals(
            NavigationDecision.ALLOW_IN_WEBVIEW,
            policy.decide("https", "school.goharshadedu.ir", isForMainFrame = true),
        )
    }

    @Test
    fun trustedHttpsSubframeLoadsInsideWebView() {
        assertEquals(
            NavigationDecision.ALLOW_IN_WEBVIEW,
            policy.decide("https", "school.goharshadedu.ir", isForMainFrame = false),
        )
    }

    @Test
    fun trustedHttpUrlOpensExternallyAndIsNotTrustedForWebView() {
        assertEquals(
            NavigationDecision.OPEN_EXTERNALLY,
            policy.decide("http", "school.goharshadedu.ir", isForMainFrame = true),
        )
        assertFalse(policy.isTrustedWebUrl("http", "school.goharshadedu.ir"))
    }

    @Test
    fun untrustedHttpsMainFrameOpensExternally() {
        assertEquals(
            NavigationDecision.OPEN_EXTERNALLY,
            policy.decide("https", "example.com", isForMainFrame = true),
        )
    }

    @Test
    fun untrustedSubframesAreBlockedWithoutExternalLaunch() {
        assertEquals(
            NavigationDecision.BLOCK,
            policy.decide("https", "example.com", isForMainFrame = false),
        )
        assertEquals(
            NavigationDecision.BLOCK,
            policy.decide("http", "example.com", isForMainFrame = false),
        )
        assertEquals(
            NavigationDecision.BLOCK,
            policy.decide("mailto", null, isForMainFrame = false),
        )
    }

    @Test
    fun allowedExternalSchemesOpenExternallyForMainFrame() {
        listOf("mailto", "tel", "sms").forEach { scheme ->
            assertEquals(
                NavigationDecision.OPEN_EXTERNALLY,
                policy.decide(scheme, null, isForMainFrame = true),
            )
        }
    }

    @Test
    fun unknownSchemesAreBlocked() {
        listOf("file", "content", "javascript", "intent").forEach { scheme ->
            assertEquals(
                NavigationDecision.BLOCK,
                policy.decide(scheme, null, isForMainFrame = true),
            )
        }
    }

    @Test
    fun lookalikeHostsAreNotTrusted() {
        assertFalse(policy.isTrustedWebUrl("https", "school.goharshadedu.ir.evil.com"))
        assertFalse(policy.isTrustedWebUrl("https", "evil-school.goharshadedu.ir"))
        assertFalse(policy.isTrustedWebUrl("https", "www.goharshadedu.ir"))
        assertFalse(policy.isTrustedWebUrl("https", "school.goharshadedu.ir."))
    }

    @Test
    fun schemeAndHostComparisonIsCaseInsensitive() {
        assertTrue(policy.isTrustedWebUrl("HTTPS", "SCHOOL.GOHARSHADEDU.IR"))
        assertEquals(
            NavigationDecision.ALLOW_IN_WEBVIEW,
            policy.decide("HTTPS", "School.Goharshadedu.ir", isForMainFrame = true),
        )
    }

    @Test
    fun webUrlsWithoutHostAreBlocked() {
        assertEquals(NavigationDecision.BLOCK, policy.decide("https", null, isForMainFrame = true))
        assertEquals(NavigationDecision.BLOCK, policy.decide("https", "", isForMainFrame = true))
    }
}
