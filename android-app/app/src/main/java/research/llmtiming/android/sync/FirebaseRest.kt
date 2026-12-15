package research.llmtiming.android.sync

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

data class AuthTokens(
    val uid: String,
    val email: String,
    val idToken: String,
    val refreshToken: String,
    val expiresInSec: Long
)

class FirebaseRestException(val code: String, message: String) : IOException(message)

class FirebaseRest(
    private val apiKey: String,
    private val projectId: String
) {
    companion object {
        fun from(context: Context): FirebaseRest {
            val app = context.applicationContext
            return FirebaseRest(
                apiKey = app.getString(research.llmtiming.android.R.string.google_api_key),
                projectId = app.getString(research.llmtiming.android.R.string.project_id)
            )
        }
    }

    suspend fun signInAnonymous(): AuthTokens = withContext(Dispatchers.IO) {
        val payload = JSONObject().put("returnSecureToken", true).toString()
        val raw = http(
            method = "POST",
            url = "https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=$apiKey",
            body = payload,
            contentType = "application/json"
        )
        FirebaseCodec.parseAuth(raw)
    }

    suspend fun refresh(refreshToken: String): AuthTokens = withContext(Dispatchers.IO) {
        val body = "grant_type=refresh_token&refresh_token=${urlEncode(refreshToken)}"
        val raw = http(
            method = "POST",
            url = "https://securetoken.googleapis.com/v1/token?key=$apiKey",
            body = body,
            contentType = "application/x-www-form-urlencoded"
        )
        FirebaseCodec.parseRefresh(raw)
    }

    suspend fun upsertProfile(
        tokens: AuthTokens,
        studyId: String,
        createdAt: Long,
        extras: Map<String, Any> = emptyMap()
    ) = withContext(Dispatchers.IO) {
        val path = "users/${tokens.uid}"
        val existing = getDocument(tokens.idToken, path)
        val fields = if (existing != null) {
            mapOf("study_id" to studyId) + extras
        } else {
            mapOf("created_at" to createdAt, "study_id" to studyId) + extras
        }
        patchDocument(tokens.idToken, path, fields)
    }

    suspend fun patchProfile(tokens: AuthTokens, fields: Map<String, Any>) = withContext(Dispatchers.IO) {
        patchDocument(tokens.idToken, "users/${tokens.uid}", fields)
    }

    suspend fun listAnnouncements(tokens: AuthTokens): List<Pair<String, String>> = withContext(Dispatchers.IO) {
        val raw = try {
            http(
                method = "GET",
                url = "https://firestore.googleapis.com/v1/projects/$projectId/databases/(default)/documents/users/${tokens.uid}/announcements",
                body = null,
                contentType = null,
                bearer = tokens.idToken
            )
        } catch (e: FirebaseRestException) {
            if (e.code == "NOT_FOUND") return@withContext emptyList()
            throw e
        }
        val docs = JSONObject(raw).optJSONArray("documents") ?: return@withContext emptyList()
        buildList {
            for (i in 0 until docs.length()) {
                val doc = docs.getJSONObject(i)
                val id = doc.getString("name").substringAfterLast('/')
                val message = doc.optJSONObject("fields")
                    ?.optJSONObject("message")
                    ?.optString("stringValue")
                    .orEmpty()
                if (message.isNotBlank()) add(id to message)
            }
        }
    }

    suspend fun uploadBatch(idToken: String, uid: String, document: Map<String, Any>): Unit =
        withContext(Dispatchers.IO) {
            val name =
                "projects/$projectId/databases/(default)/documents/users/$uid/batches/${UUID.randomUUID()}"
            val write = JSONObject()
                .put(
                    "update",
                    JSONObject()
                        .put("name", name)
                        .put("fields", FirebaseCodec.firestoreFields(document))
                )
            val raw = http(
                method = "POST",
                url = "https://firestore.googleapis.com/v1/projects/$projectId/databases/(default)/documents:commit",
                body = JSONObject().put("writes", JSONArray().put(write)).toString(),
                contentType = "application/json",
                bearer = idToken
            )
            if (!raw.contains("\"writeResults\"")) {
                throw FirebaseRestException("UPLOAD_FAILED", raw.ifBlank { "Upload failed" })
            }
        }

    private fun getDocument(idToken: String, path: String): JSONObject? {
        return try {
            val raw = http(
                method = "GET",
                url = "https://firestore.googleapis.com/v1/projects/$projectId/databases/(default)/documents/$path",
                body = null,
                contentType = null,
                bearer = idToken
            )
            JSONObject(raw)
        } catch (e: FirebaseRestException) {
            if (e.code == "NOT_FOUND" || e.message?.contains("NOT_FOUND") == true) null else throw e
        }
    }

    private fun patchDocument(idToken: String, path: String, fields: Map<String, Any>) {
        val name = "projects/$projectId/databases/(default)/documents/$path"
        val write = JSONObject()
            .put(
                "update",
                JSONObject()
                    .put("name", name)
                    .put("fields", FirebaseCodec.firestoreFields(fields))
            )
            .put("updateMask", JSONObject().put("fieldPaths", JSONArray(fields.keys.toList())))
        http(
            method = "POST",
            url = "https://firestore.googleapis.com/v1/projects/$projectId/databases/(default)/documents:commit",
            body = JSONObject().put("writes", JSONArray().put(write)).toString(),
            contentType = "application/json",
            bearer = idToken
        )
    }

    private fun http(
        method: String,
        url: String,
        body: String?,
        contentType: String?,
        bearer: String? = null
    ): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = method
            conn.connectTimeout = 15_000
            conn.readTimeout = 15_000
            conn.doInput = true
            if (bearer != null) conn.setRequestProperty("Authorization", "Bearer $bearer")
            if (body != null) {
                conn.doOutput = true
                if (contentType != null) conn.setRequestProperty("Content-Type", contentType)
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.readText().orEmpty()
            if (conn.responseCode !in 200..299) {
                throw FirebaseRestException(FirebaseCodec.errorCode(raw), FirebaseCodec.errorMessage(raw))
            }
            return raw
        } catch (e: FirebaseRestException) {
            throw e
        } catch (e: IOException) {
            throw FirebaseRestException(
                "NETWORK",
                e.localizedMessage ?: "A network error has occurred"
            )
        } finally {
            conn.disconnect()
        }
    }

    private fun urlEncode(value: String): String =
        java.net.URLEncoder.encode(value, Charsets.UTF_8.name())
}

object FirebaseCodec {
    fun firestoreFields(map: Map<String, Any>): JSONObject {
        val fields = JSONObject()
        for ((key, value) in map) fields.put(key, firestoreValue(value))
        return fields
    }

    fun firestoreValue(value: Any?): JSONObject = when (value) {
        is Number -> JSONObject().put("integerValue", value.toLong().toString())
        is Boolean -> JSONObject().put("booleanValue", value)
        is Map<*, *> -> {
            val fields = JSONObject()
            for ((key, nested) in value) {
                if (nested != null) fields.put(key.toString(), firestoreValue(nested))
            }
            JSONObject().put("mapValue", JSONObject().put("fields", fields))
        }
        is List<*> -> {
            val values = JSONArray()
            for (item in value) if (item != null) values.put(firestoreValue(item))
            JSONObject().put("arrayValue", JSONObject().put("values", values))
        }
        else -> JSONObject().put("stringValue", value?.toString() ?: "")
    }

    fun parseAuth(raw: String): AuthTokens {
        val json = JSONObject(raw)
        return AuthTokens(
            uid = json.getString("localId"),
            email = json.optString("email"),
            idToken = json.getString("idToken"),
            refreshToken = json.getString("refreshToken"),
            expiresInSec = json.optString("expiresIn", "3600").toLongOrNull() ?: 3600L
        )
    }

    fun parseRefresh(raw: String): AuthTokens {
        val json = JSONObject(raw)
        return AuthTokens(
            uid = json.getString("user_id"),
            email = json.optString("email", ""),
            idToken = json.getString("id_token"),
            refreshToken = json.getString("refresh_token"),
            expiresInSec = json.optString("expires_in", "3600").toLongOrNull() ?: 3600L
        )
    }

    fun errorCode(raw: String): String {
        return try {
            val error = JSONObject(raw).optJSONObject("error") ?: return "UNKNOWN"
            val status = error.optString("status")
            if (status.isNotBlank()) return status
            val message = error.optString("message")
            if (message.isNotBlank()) {
                return message.substringBefore(" :").substringBefore(":").trim()
            }
            if (error.optInt("code", 0) == 404) "NOT_FOUND" else "UNKNOWN"
        } catch (_: Exception) {
            "UNKNOWN"
        }
    }

    fun errorMessage(raw: String): String {
        return try {
            val error = JSONObject(raw).optJSONObject("error") ?: return raw.ifBlank { "Request failed" }
            val message = error.optString("message")
            val status = error.optString("status")
            when {
                status.isNotBlank() && message.isNotBlank() && status != message -> "$status: $message"
                message.isNotBlank() -> message
                status.isNotBlank() -> status
                else -> raw
            }
        } catch (_: Exception) {
            raw.ifBlank { "Request failed" }
        }
    }
}
