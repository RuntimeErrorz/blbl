@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package blbl.cat3399.feature.player.engine

import android.media.MediaDrm
import android.net.Uri
import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.datasource.DataSpec
import androidx.media3.exoplayer.drm.DefaultDrmSessionManager
import androidx.media3.exoplayer.drm.DrmSessionManager
import androidx.media3.exoplayer.drm.ExoMediaDrm
import androidx.media3.exoplayer.drm.FrameworkMediaDrm
import androidx.media3.exoplayer.drm.MediaDrmCallback
import androidx.media3.exoplayer.drm.MediaDrmCallbackException
import androidx.media3.exoplayer.drm.UnsupportedDrmException
import blbl.cat3399.core.log.AppLog
import blbl.cat3399.core.net.BiliClient
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit

internal object BiliWidevineDrm {
    private const val TAG = "BiliDrm"
    private const val LICENSE_URL = "https://bvc-drm.bilivideo.com/bili_widevine"
    private val OCTET_STREAM = "application/octet-stream".toMediaType()

    private val provisionClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    fun createSessionManager(forceL3: Boolean = false): DrmSessionManager {
        val provider =
            ExoMediaDrm.Provider { uuid ->
                openWidevineMediaDrm(uuid = uuid, forceL3 = forceL3)
            }
        return DefaultDrmSessionManager.Builder()
            .setUuidAndExoMediaDrmProvider(C.WIDEVINE_UUID, provider)
            .setMultiSession(true)
            .build(BiliWidevineDrmCallback())
    }

    private fun openWidevineMediaDrm(
        uuid: UUID,
        forceL3: Boolean,
    ): ExoMediaDrm {
        val drm =
            try {
                FrameworkMediaDrm.newInstance(uuid)
            } catch (e: UnsupportedDrmException) {
                AppLog.e(TAG, "openWidevineMediaDrm unsupported uuid=$uuid", e)
                throw e
            }
        val initialLevel = runCatching { drm.getPropertyString("securityLevel") }.getOrDefault("unknown")
        val vendor = runCatching { drm.getPropertyString(MediaDrm.PROPERTY_VENDOR) }.getOrDefault("unknown")
        val version = runCatching { drm.getPropertyString(MediaDrm.PROPERTY_VERSION) }.getOrDefault("unknown")
        val maxHdcp = runCatching { drm.getPropertyString("maxHdcpLevel") }.getOrDefault("unknown")
        var effectiveLevel = initialLevel
        if (forceL3 && !initialLevel.equals("L3", ignoreCase = true)) {
            runCatching {
                drm.setPropertyString("securityLevel", "L3")
                effectiveLevel = drm.getPropertyString("securityLevel")
            }.onFailure { err ->
                AppLog.w(TAG, "failed to force securityLevel=L3 (current=$initialLevel)", err)
            }
        }
        AppLog.i(
            TAG,
            "opened Widevine vendor=$vendor version=$version level=$initialLevel->$effectiveLevel " +
                "maxHdcp=$maxHdcp forceL3=$forceL3",
        )
        return drm
    }

    private class BiliWidevineDrmCallback : MediaDrmCallback {
        override fun executeProvisionRequest(
            uuid: UUID,
            request: ExoMediaDrm.ProvisionRequest,
        ): ByteArray {
            val signedRequest = String(request.data, Charsets.UTF_8)
            val baseUrls = buildProvisionBaseUrls(request.defaultUrl)
            var lastError: Throwable? = null
            for ((index, baseUrl) in baseUrls.withIndex()) {
                val separator = if (baseUrl.contains('?')) "&" else "?"
                val url = "$baseUrl${separator}signedRequest=$signedRequest"
                val startMs = SystemClock.elapsedRealtime()
                AppLog.i(TAG, "provision start attempt=${index + 1}/${baseUrls.size} host=${Uri.parse(baseUrl).host} reqLen=${signedRequest.length}")
                val httpRequest =
                    Request.Builder()
                        .url(url)
                        .post(ByteArray(0).toRequestBody(null))
                        .build()
                try {
                    return executeHttp(
                        client = provisionClient,
                        request = httpRequest,
                        kind = "provision",
                        startMs = startMs,
                    )
                } catch (e: MediaDrmCallbackException) {
                    lastError = e
                    AppLog.w(TAG, "provision attempt=${index + 1} failed host=${Uri.parse(baseUrl).host}", e)
                }
            }
            throw (lastError as? MediaDrmCallbackException)
                ?: MediaDrmCallbackException(
                    DataSpec(Uri.parse(request.defaultUrl)),
                    Uri.parse(request.defaultUrl),
                    emptyMap(),
                    0L,
                    lastError ?: IOException("provision failed"),
                )
        }

        override fun executeKeyRequest(
            uuid: UUID,
            request: ExoMediaDrm.KeyRequest,
        ): ByteArray {
            val targetUrl = request.licenseServerUrl.trim().ifBlank { LICENSE_URL }
            val startMs = SystemClock.elapsedRealtime()
            AppLog.i(TAG, "keyRequest start url=$targetUrl reqBytes=${request.data.size} type=${request.requestType}")
            val httpRequest =
                Request.Builder()
                    .url(targetUrl)
                    .header("User-Agent", BiliClient.prefs.userAgent)
                    .header("Referer", "https://www.bilibili.com/")
                    .header("Origin", "https://www.bilibili.com")
                    .post(request.data.toRequestBody(OCTET_STREAM))
                    .build()
            return executeHttp(
                client = BiliClient.apiOkHttp,
                request = httpRequest,
                kind = "keyRequest",
                startMs = startMs,
            )
        }

        private fun buildProvisionBaseUrls(defaultUrl: String): List<String> {
            val trimmed = defaultUrl.trim()
            val cnUrl =
                if (trimmed.contains("://www.googleapis.com/", ignoreCase = true)) {
                    trimmed.replaceFirst("://www.googleapis.com/", "://www.googleapis.cn/", ignoreCase = true)
                } else {
                    null
                }
            // Prefer Google's China-accessible endpoint first on mainland networks, with original defaultUrl as fallback.
            return listOfNotNull(cnUrl, trimmed).distinct()
        }

        private fun executeHttp(
            client: OkHttpClient,
            request: Request,
            kind: String,
            startMs: Long,
        ): ByteArray {
            val url = request.url.toString()
            val dataSpec = DataSpec(Uri.parse(url))
            try {
                client.newCall(request).execute().use { response ->
                    val bytes = response.body?.bytes() ?: ByteArray(0)
                    val costMs = SystemClock.elapsedRealtime() - startMs
                    val headers = response.headers.toMultimap()
                    if (!response.isSuccessful) {
                        val preview = String(bytes, Charsets.UTF_8).take(240)
                        AppLog.e(TAG, "$kind failed http=${response.code} bytes=${bytes.size} costMs=$costMs host=${request.url.host} preview=$preview")
                        throw MediaDrmCallbackException(
                            dataSpec,
                            Uri.parse(url),
                            headers,
                            bytes.size.toLong(),
                            IOException("HTTP ${response.code} ${response.message}"),
                        )
                    }
                    AppLog.i(TAG, "$kind ok http=${response.code} reqBytes=${request.body?.contentLength() ?: 0} respBytes=${bytes.size} costMs=$costMs host=${request.url.host}")
                    return bytes
                }
            } catch (e: MediaDrmCallbackException) {
                throw e
            } catch (t: Throwable) {
                val costMs = SystemClock.elapsedRealtime() - startMs
                AppLog.e(TAG, "$kind error costMs=$costMs host=${request.url.host}", t)
                throw MediaDrmCallbackException(
                    dataSpec,
                    Uri.parse(url),
                    emptyMap(),
                    0L,
                    t,
                )
            }
        }
    }
}
