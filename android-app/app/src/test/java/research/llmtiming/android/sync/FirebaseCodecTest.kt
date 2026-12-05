package research.llmtiming.android.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FirebaseCodecTest {
    @Test
    fun encodesFirestoreTypes() {
        val fields = FirebaseCodec.firestoreFields(
            mapOf(
                "timestamp" to 10L,
                "module" to "llm",
                "n_real" to 3
            )
        )
        assertEquals("10", fields.getJSONObject("timestamp").getString("integerValue"))
        assertEquals("llm", fields.getJSONObject("module").getString("stringValue"))
        assertEquals("3", fields.getJSONObject("n_real").getString("integerValue"))
    }

    @Test
    fun encodesEventListAsOneArray() {
        val fields = FirebaseCodec.firestoreFields(
            mapOf(
                "events" to listOf(
                    mapOf("timestamp" to 5L, "module" to "llm")
                )
            )
        )
        val values = fields.getJSONObject("events").getJSONObject("arrayValue").getJSONArray("values")
        val nested = values.getJSONObject(0).getJSONObject("mapValue").getJSONObject("fields")
        assertEquals("5", nested.getJSONObject("timestamp").getString("integerValue"))
        assertEquals("llm", nested.getJSONObject("module").getString("stringValue"))
    }

    @Test
    fun parsesIdentityToolkitErrors() {
        val raw = """{"error":{"code":400,"message":"EMAIL_EXISTS","errors":[{"message":"EMAIL_EXISTS"}]}}"""
        assertEquals("EMAIL_EXISTS", FirebaseCodec.errorCode(raw))
        val missing = """{"error":{"code":404,"message":"No document","status":"NOT_FOUND"}}"""
        assertEquals("NOT_FOUND", FirebaseCodec.errorCode(missing))
        assertTrue(FirebaseCodec.errorMessage(missing).contains("NOT_FOUND"))
    }

    @Test
    fun parsesAuthTokens() {
        val tokens = FirebaseCodec.parseAuth(
            """{"localId":"abc","email":"a@b.c","idToken":"id","refreshToken":"r","expiresIn":"3600"}"""
        )
        assertEquals("abc", tokens.uid)
        assertEquals("a@b.c", tokens.email)
        assertEquals("id", tokens.idToken)
    }
}
