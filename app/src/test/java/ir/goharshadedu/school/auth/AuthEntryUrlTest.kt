package ir.goharshadedu.school.auth

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthEntryUrlTest {

    @Test
    fun recognizesAccountPaths() {
        assertTrue(AuthEntryUrl.isAccountPath("/my-account"))
        assertTrue(AuthEntryUrl.isAccountPath("/my-account/"))
        assertTrue(AuthEntryUrl.isAccountPath("/my-account/orders/"))
        assertTrue(AuthEntryUrl.isAccountPath("/my-account/downloads"))
        assertTrue(AuthEntryUrl.isAccountPath("/My-Account/Orders"))
    }

    @Test
    fun ignoresOtherPaths() {
        assertFalse(AuthEntryUrl.isAccountPath(null))
        assertFalse(AuthEntryUrl.isAccountPath(""))
        assertFalse(AuthEntryUrl.isAccountPath("/"))
        assertFalse(AuthEntryUrl.isAccountPath("/my-account-foo"))
        assertFalse(AuthEntryUrl.isAccountPath("/blog/my-account/"))
    }
}
