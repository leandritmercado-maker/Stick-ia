package com.example.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

private const val PREFS_NAME = "estick_ia_veo_prefs"
private const val KEY_GEMINI_API = "veo_gemini_api_key"
private const val KEY_ASPECT_RATIO = "veo_aspect_ratio"
private const val KEY_FAST_MODEL = "veo_use_fast_model"

private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta"
private const val MODEL_VEO_STANDARD = "veo-3.1-generate-001"
private const val MODEL_VEO_FAST = "veo-3.1-fast-generate-001"
private const val POLL_INTERVAL_MS = 8_000L
private const val MAX_POLL_ATTEMPTS = 24 // ~3.2 minutes

class VeoPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getApiKey(): String = prefs.getString(KEY_GEMINI_API, "").orEmpty().trim()

    fun setApiKey(key: String) {
        prefs.edit().putString(KEY_GEMINI_API, key.trim()).apply()
    }

    fun clearApiKey() {
        prefs.edit().remove(KEY_GEMINI_API).apply()
    }

    fun getAspectRatio(): String = prefs.getString(KEY_ASPECT_RATIO, "9:16") ?: "9:16"

    fun setAspectRatio(ratio: String) {
        prefs.edit().putString(KEY_ASPECT_RATIO, ratio).apply()
    }

    fun useFastModel(): Boolean = prefs.getBoolean(KEY_FAST_MODEL, true)

    fun setUseFastModel(fast: Boolean) {
        prefs.edit().putBoolean(KEY_FAST_MODEL, fast).apply()
    }
}

class VeoVideoRepository {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun generateVideoToFile(
        apiKey: String,
        prompt: String,
        aspectRatio: String,
        useFastModel: Boolean,
        outputFile: File,
        onStatus: (String) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        require(cleanKey.isNotEmpty()) { "Falta tu clave API de Gemini para crear videos con Veo 3.1." }

        val modelName = if (useFastModel) MODEL_VEO_FAST else MODEL_VEO_STANDARD
        onStatus("Enviando solicitud a Veo 3.1…")

        val bodyJson = JSONObject().apply {
            put(
                "instances",
                JSONArray().put(
                    JSONObject().put("prompt", prompt)
                )
            )
            put(
                "parameters",
                JSONObject().apply {
                    put("aspectRatio", aspectRatio)
                    put("sampleCount", 1)
                }
            )
        }

        val startRequest = Request.Builder()
            .url("$BASE_URL/models/$modelName:predictLongRunning")
            .header("x-goog-api-key", cleanKey)
            .post(bodyJson.toString().toRequestBody(jsonMediaType))
            .build()

        val operationName = client.newCall(startRequest).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException(parseErrorMessage(raw, resp.code))
            }
            val json = JSONObject(raw)
            json.optString("name").takeIf { it.isNotBlank() }
                ?: throw IllegalStateException("Veo no devolvió un identificador de operación.")
        }

        // Poll until done
        var videoUri: String? = null
        for (attempt in 1..MAX_POLL_ATTEMPTS) {
            delay(POLL_INTERVAL_MS)
            val elapsedSec = (attempt * POLL_INTERVAL_MS) / 1000
            onStatus("Creando video con Veo 3.1… (${elapsedSec} s)")

            val pollPath = operationName.trimStart('/')
            val pollRequest = Request.Builder()
                .url("$BASE_URL/$pollPath")
                .header("x-goog-api-key", cleanKey)
                .get()
                .build()

            client.newCall(pollRequest).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException(parseErrorMessage(raw, resp.code))
                }
                val json = JSONObject(raw)
                if (json.has("error")) {
                    val err = json.optJSONObject("error")
                    val msg = err?.optString("message").orEmpty().ifBlank { "Error al generar video." }
                    throw IllegalStateException(msg)
                }
                if (json.optBoolean("done", false)) {
                    val responseObj = json.optJSONObject("response")
                        ?.optJSONObject("generateVideoResponse")
                    val samples = responseObj?.optJSONArray("generatedSamples")
                    val firstUri = samples
                        ?.optJSONObject(0)
                        ?.optJSONObject("video")
                        ?.optString("uri")
                        .orEmpty()
                    if (firstUri.isBlank()) {
                        val reasons = responseObj?.optJSONArray("raiMediaFilteredReasons")
                        val reasonText = if (reasons != null && reasons.length() > 0) {
                            reasons.optString(0)
                        } else {
                            ""
                        }
                        val detail = if (reasonText.isNotBlank()) {
                            "Video filtrado por seguridad: $reasonText"
                        } else {
                            "Veo terminó pero no devolvió ningún video."
                        }
                        throw IllegalStateException(detail)
                    }
                    videoUri = firstUri
                }
            }
            if (videoUri != null) break
        }

        val finalUri = videoUri
            ?: throw IllegalStateException("La generación del video tardó demasiado. Intenta de nuevo.")

        onStatus("Descargando video…")
        val downloadRequest = Request.Builder()
            .url(finalUri)
            .header("x-goog-api-key", cleanKey)
            .get()
            .build()

        client.newCall(downloadRequest).execute().use { resp ->
            if (!resp.isSuccessful) {
                val raw = resp.body?.string().orEmpty()
                throw IllegalStateException(parseErrorMessage(raw, resp.code))
            }
            val bodyStream = resp.body?.byteStream()
                ?: throw IllegalStateException("El archivo de video llegó vacío.")
            bodyStream.use { input ->
                FileOutputStream(outputFile).use { output ->
                    input.copyTo(output)
                }
            }
        }

        outputFile
    }

    private fun parseErrorMessage(raw: String, code: Int): String {
        return try {
            val msg = JSONObject(raw)
                .optJSONObject("error")
                ?.optString("message")
                .orEmpty()
            if (msg.isNotBlank()) "Error $code: $msg" else "Error HTTP $code al conectar con Veo."
        } catch (_: Exception) {
            "Error HTTP $code al conectar con Veo."
        }
    }
}
