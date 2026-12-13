// SPDX-License-Identifier: GPL-3.0-or-later
// A Play Asset Delivery pack holding one voice model (P5-03, ARCHITECTURE §14). The model is never
// committed: `stageModel` copies it from `-Preadlark.modelsDir=<folder>` into src/main/assets/ and
// checks its size and SHA-256 against the bundled manifest, so a pack can only ship the pinned bytes.
// Applied by :kokoro_pack and :phonon_pack, which set `extra["readlark.pack"]` first.
import java.security.MessageDigest

val packName = extra["readlark.pack"] as String
val manifestFile = rootProject.file("models/src/main/assets/models/manifest.json")
val assetsDir = layout.projectDirectory.dir("src/main/assets")
val modelsDir = providers.gradleProperty("readlark.modelsDir")

val stageModel = tasks.register("stageModel") {
    group = "readlark"
    description = "Copies and verifies the pinned model for $packName"
    inputs.file(manifestFile)
    inputs.property("modelsDir", modelsDir.orElse(""))
    outputs.dir(assetsDir)
    // Locals, not the script's values: a task action may not hold the script (configuration cache).
    val pack = packName
    val manifest = manifestFile
    val assets = assetsDir.asFile
    val source = modelsDir
    doLast {
        @Suppress("UNCHECKED_CAST")
        val models = (groovy.json.JsonSlurper().parse(manifest) as Map<String, Any>)["models"] as List<Map<String, Any>>
        val entry = models.single { it["playAssetPack"] == pack }
        val name = entry["fileName"] as String
        val bytes = (entry["bytes"] as Number).toLong()
        val sha = entry["sha256"] as String
        val target = File(assets, name)
        val from = source.orNull?.let { File(it, name) }
        if (from != null) {
            assets.mkdirs()
            assets.listFiles().orEmpty().filter { it.name != name }.forEach { it.delete() }
            from.copyTo(target, overwrite = true)
        }
        check(target.isFile) { "$pack: pass -Preadlark.modelsDir=<folder holding $name>" }
        val digest = MessageDigest.getInstance("SHA-256")
        target.inputStream().use { input ->
            val buffer = ByteArray(1 shl 16)
            generateSequence { input.read(buffer).takeIf { it >= 0 } }.forEach { digest.update(buffer, 0, it) }
        }
        val actual = digest.digest().joinToString("") { String.format(java.util.Locale.ROOT, "%02x", it) }
        if (target.length() != bytes || actual != sha) {
            target.delete()
            throw GradleException("$pack: $name does not match the pinned size and SHA-256")
        }
    }
}

// Every task that packs the assets waits for the verified model.
tasks.configureEach {
    if (name != "stageModel" && name.contains("AssetPack", ignoreCase = true)) dependsOn(stageModel)
}
