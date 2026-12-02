package app.kairn.data

/**
 * Self-update from GitHub releases: opt-in (Settings > About), asks for a JSON document and identifies itself
 * as the app name and version, with no identifier or install id. A download is accepted only when the byte
 * count matches the asset, and the system installer does the installing.
 */
object Update {

    const val REPO = "pham-noah/kairn-reader"

    data class Release(
        val version: String,      // "0.8.1", tag with the "v" removed
        val url: String,          // browser_download_url of the APK
        val size: Long,           // bytes, from the release asset
        val notes: String,        // release body, may be empty
        val page: String,         // html_url of the release
    )

    /** What one check produced. "No update" and "could not ask" are different answers, so they differ. */
    sealed interface Check {
        data class Found(val release: Release) : Check
        data object Current : Check
        data object Failed : Check
    }

    /** Null on any failure OR when there is nothing newer: for callers that only care about the release. */
    suspend fun check(currentVersion: String, timeoutMs: Int = 8000): Release? =
        (look(currentVersion, timeoutMs) as? Check.Found)?.release

    suspend fun look(currentVersion: String, timeoutMs: Int = 8000): Check =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val o = fetchJson(currentVersion, timeoutMs) ?: return@withContext Check.Failed
            val tag = o.optString("tag_name").removePrefix("v").trim()
            if (tag.isEmpty()) return@withContext Check.Failed
            if (!isNewer(tag, currentVersion)) return@withContext Check.Current
            val asset = apkAsset(o.optJSONArray("assets")) ?: return@withContext Check.Current
            Check.Found(
                Release(
                    version = tag,
                    url = asset.url,
                    size = asset.size,
                    notes = o.optString("body").orEmpty(),
                    page = o.optString("html_url").orEmpty(),
                ),
            )
        }

    /** The release JSON, or null. No exceptions out. */
    private fun fetchJson(currentVersion: String, timeoutMs: Int): org.json.JSONObject? = runCatching {
        val c = java.net.URL("https://api.github.com/repos/$REPO/releases/latest").openConnection() as java.net.HttpURLConnection
        c.connectTimeout = timeoutMs
        c.readTimeout = timeoutMs
        c.setRequestProperty("Accept", "application/vnd.github+json")
        // The whole User-Agent, deliberately: the app and its version, and no device id, no install id.
        c.setRequestProperty("User-Agent", "Kairn/$currentVersion")
        try {
            if (c.responseCode != 200) return@runCatching null
            // Bounded: a release body is tens of kilobytes, and an endpoint that answers with a stream must not
            // be able to fill the phone's memory through this app. Same ceiling as the catalog reader.
            val body = c.inputStream.bufferedReader().use { r ->
                val buf = CharArray(16 * 1024)
                val out = StringBuilder()
                while (out.length < MAX_RELEASE_BYTES) {
                    val n = r.read(buf)
                    if (n <= 0) break
                    out.append(buf, 0, n)
                }
                out.toString()
            }
            org.json.JSONObject(body)
        } finally {
            c.disconnect()
        }
    }.getOrNull()

    private class Asset(val url: String, val size: Long)

    private const val MAX_RELEASE_BYTES = 512 * 1024

    /** The arm64 APK when the release has one, otherwise the first APK on it. */
    private fun apkAsset(assets: org.json.JSONArray?): Asset? {
        if (assets == null) return null
        val all = (0 until assets.length()).mapNotNull { i ->
            val a = assets.optJSONObject(i) ?: return@mapNotNull null
            val name = a.optString("name")
            if (!name.endsWith(".apk", ignoreCase = true)) return@mapNotNull null
            val url = a.optString("browser_download_url").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            Triple(name, url, a.optLong("size", 0L))
        }
        if (all.isEmpty()) return null
        val chosen = all.firstOrNull { it.first.contains("arm64", true) } ?: all.first()
        return Asset(chosen.second, chosen.third)
    }

    /** "0.8.0" against "0.7.5": numeric on the first three parts, non-numeric parts ignored. */
    fun isNewer(candidate: String, current: String): Boolean {
        // The tag is remote text: a release named "9.9.99999999999999999" must read as "not newer", not
        // throw a NumberFormatException out of the check.
        val a = semver(candidate) ?: return false
        val b = semver(current) ?: return false
        for (i in 0..2) if (a[i] != b[i]) return a[i] > b[i]
        return false
    }

    private fun semver(text: String): IntArray? = runCatching {
        // Whole numeric parts only: a 17-digit run must not be read as its first six digits.
        val m = Regex("(?<!\\d)(\\d{1,6})\\.(\\d{1,6})\\.(\\d{1,6})(?!\\d)").find(text) ?: return@runCatching null
        intArrayOf(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())
    }.getOrNull()

    /**
     * A release tag turned into a cache file name. The tag is remote text: "0.9.5" stays, and a tag carrying
     * a path ("../../x") is reduced to letters, digits, dots and dashes - a download must land in its folder.
     */
    internal fun downloadFileName(version: String): String {
        val safe = version
            .filter { it.isLetterOrDigit() || it == '.' || it == '-' || it == '_' }
            .take(40)
            .trim('.', '-', '_')
        return "kairn-" + safe.ifEmpty { "update" } + ".apk"
    }

    /**
     * Downloads [r] into the app's cache and returns the file only if it arrived whole. A short file is a
     * broken installer prompt, so it is deleted rather than handed to the user.
     */
    suspend fun download(
        ctx: android.content.Context,
        r: Release,
        onProgress: (Float) -> Unit = {},
    ): java.io.File? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val dir = java.io.File(ctx.cacheDir, "updates").apply { mkdirs() }
        val target = java.io.File(dir, downloadFileName(r.version))
        runCatching {
            val c = java.net.URL(r.url).openConnection() as java.net.HttpURLConnection
            c.connectTimeout = 15000
            c.readTimeout = 20000
            c.instanceFollowRedirects = true
            c.setRequestProperty("User-Agent", "Kairn")
            try {
                if (c.responseCode != 200) return@runCatching null
                val total = if (c.contentLengthLong > 0) c.contentLengthLong else r.size
                var written = 0L
                val main = android.os.Handler(android.os.Looper.getMainLooper())
                var lastPct = -1
                c.inputStream.use { input ->
                    target.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            out.write(buf, 0, n)
                            written += n
                            if (total > 0) {
                                // Compose state is written from the UI thread only: the callback crosses back
                                // here, and only when the percentage actually moved.
                                val pct = ((written.toFloat() / total) * 100).toInt()
                                if (pct != lastPct) { lastPct = pct; main.post { onProgress(pct / 100f) } }
                            }
                        }
                    }
                }
                if (total > 0 && written != total) return@runCatching null
                target
            } finally {
                c.disconnect()
            }
        }.getOrNull().also { ok ->
            if (ok == null) runCatching { target.delete() }
        }
    }

    /**
     * Hands the APK to the system installer. Kairn does not install anything itself: the user sees the
     * normal "do you want to update" prompt, and Android only installs an APK signed by the same key.
     */
    fun install(ctx: android.content.Context, apk: java.io.File): Boolean = runCatching {
        val uri = androidx.core.content.FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", apk)
        val i = android.content.Intent(android.content.Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(i)
        true
    }.getOrDefault(false)
}
