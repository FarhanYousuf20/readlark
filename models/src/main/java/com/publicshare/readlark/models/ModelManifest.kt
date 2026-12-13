// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.models

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** One voice model the app trusts (A4 §1): the exact file, its size and its pinned SHA-256. */
data class ModelEntry(
    val id: String,
    /** The runtime that loads it: `mediapipe` (A4 §1). */
    val engine: String,
    val displayName: String,
    val fileName: String,
    val bytes: Long,
    val sha256: String,
    val licence: String,
    val voices: List<String>,
    val minRamMb: Int,
    val abis: List<String>,
    /** Immutable URLs (a tag or a commit, never `main`), tried in order (A4 §2). */
    val mirrors: List<String>,
    val playAssetPack: String?,
)

/**
 * The model manifest compiled into the APK (`assets/models/manifest.json`, A4 §1). It is never
 * fetched from the network, so a hacked mirror cannot change which file the app trusts (A5 T-03).
 * A model without a pinned hash or size, or on a mutable URL, is refused; so is an unknown schema.
 */
object ModelManifest {
    const val ASSET = "models/manifest.json"
    const val SCHEMA = 1

    /** Kokoro: one file for both of its rungs, GPU and CPU (§11.5's silent step needs no second download). */
    const val KOKORO = "kokoro-82m-v1"

    /** Phonon, the lighter voice (§11.1). */
    const val PHONON = "phonon-31m-v1"

    fun parse(json: String): List<ModelEntry> {
        val root = JSONObject(json)
        require(root.getInt("schema") == SCHEMA) { "unknown model manifest schema" }
        val models = root.getJSONArray("models")
        return (0 until models.length()).map { entry(models.getJSONObject(it)) }
    }

    private fun entry(o: JSONObject): ModelEntry {
        val sha = o.getString("sha256").lowercase()
        require(SHA256.matches(sha)) { "model ${o.optString("id")} has no pinned SHA-256" }
        val mirrors = strings(o.getJSONArray("mirrors"))
        require(mirrors.isNotEmpty() && mirrors.all(::immutable)) {
            "model ${o.optString("id")}: mirrors must be pinned HTTPS URLs"
        }
        return ModelEntry(
            id = o.getString("id"),
            engine = o.getString("engine"),
            displayName = o.getString("displayName"),
            fileName = o.getString("fileName"),
            bytes = o.getLong("bytes").also { require(it > 0) { "model ${o.optString("id")} has no size" } },
            sha256 = sha,
            licence = o.getString("licence"),
            voices = strings(o.getJSONArray("voices")),
            minRamMb = o.getInt("minRamMb"),
            abis = strings(o.getJSONArray("abis")),
            mirrors = mirrors,
            playAssetPack = o.optString("playAssetPack").ifBlank { null },
        )
    }

    /** HTTPS, and a commit or release tag in the path: never a branch name like `main` or `latest`. */
    private fun immutable(url: String): Boolean =
        url.startsWith("https://") && MUTABLE.none { "/$it/" in url || url.endsWith("/$it") }

    private fun strings(a: JSONArray): List<String> = (0 until a.length()).map(a::getString)

    private val SHA256 = Regex("^[0-9a-f]{64}$")
    private val MUTABLE = listOf("main", "master", "latest")
}

/**
 * Installed models (A3): `models/<sha>/<fileName>` in `noBackupFilesDir`, never backed up. A model
 * counts as installed only when its file is there whole, at the exact pinned size; the install step
 * (P5-02) has already checked the SHA-256 before the rename that puts it there (A4 §2, I2).
 */
class ModelStore(private val root: File) {
    fun fileOf(entry: ModelEntry): File = File(File(root, entry.sha256), entry.fileName)

    /** The model's file if it is installed, else null. */
    fun installed(entry: ModelEntry): File? = fileOf(entry).takeIf { it.isFile && it.length() == entry.bytes }

    /** MediaPipe's own cache for this model, one per model file (ARCHITECTURE §5.6). */
    fun cacheDir(entry: ModelEntry): File = File(File(root, entry.sha256), CACHE).apply { mkdirs() }

    private companion object {
        const val CACHE = "cache"
    }
}
