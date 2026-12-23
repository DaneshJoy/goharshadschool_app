package ir.goharshadedu.school.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthCookiesTest {

    @Test
    fun detectsLoggedInCookie() {
        assertTrue(
            AuthCookies.isLoggedIn(
                "wordpress_logged_in_abc123=user%7C1700000000%7Ctoken; wordpress_sec_abc123=secret",
            ),
        )
        assertTrue(AuthCookies.isLoggedIn("foo=1; wordpress_logged_in_x=value"))
    }

    @Test
    fun ignoresMissingOrUnrelatedCookies() {
        assertFalse(AuthCookies.isLoggedIn(null))
        assertFalse(AuthCookies.isLoggedIn(""))
        assertFalse(AuthCookies.isLoggedIn("wordpress_test_cookie=WP%20Cookie%20check"))
        assertFalse(AuthCookies.isLoggedIn("wordpress_logged_in_abc123="))
    }

    @Test
    fun mergeUpdatesAndAddsCookies() {
        val merged = AuthCookies.merge(
            "existing=1; wordpress_logged_in_x=old",
            listOf(
                "wordpress_logged_in_x=new; path=/; HttpOnly; Secure",
                "PHPSESSID=session123; path=/; secure",
            ),
        )

        assertEquals("existing=1; wordpress_logged_in_x=new; PHPSESSID=session123", merged)
    }

    @Test
    fun mergeRemovesExpiredOrEmptyCookies() {
        val merged = AuthCookies.merge(
            "a=1; b=2; c=3",
            listOf(
                "a=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/",
                "b=gone; path=/; Max-Age=0",
                "c=updated; path=/",
            ),
        )

        assertEquals("c=updated", merged)
    }
}
