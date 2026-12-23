package ir.goharshadedu.school.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AuthNonceParserTest {

    @Test
    fun parsesHiddenNonceInput() {
        val html = """
            <form class="custom-ajax-form">
                <input type="hidden" id="nonce" name="nonce" value="2233bf4e1e" />
                <input type="text" name="username" value="not-a-nonce" />
            </form>
        """.trimIndent()

        assertEquals("2233bf4e1e", AuthNonceParser.parse(html))
    }

    @Test
    fun parsesNonceWhenValueComesBeforeName() {
        val html = """<input type="hidden" value="abc987" id="nonce" name='nonce'>"""

        assertEquals("abc987", AuthNonceParser.parse(html))
    }

    @Test
    fun fallsBackToInlineParams() {
        val html = """
            <script>
                var custom_woo_login_register_params={
                    "ajax_url":"https://school.goharshadedu.ir/wp-admin/admin-ajax.php",
                    "nonce":"99887766aa",
                    "login_redirect_url":"https://school.goharshadedu.ir/my-account/"
                };
            </script>
        """.trimIndent()

        assertEquals("99887766aa", AuthNonceParser.parse(html))
    }

    @Test
    fun returnsNullWhenNonceMissing() {
        assertNull(AuthNonceParser.parse("<html><body>No form here</body></html>"))
        assertNull(AuthNonceParser.parse("""<input type="hidden" name="nonce" value="">"""))
    }
}
