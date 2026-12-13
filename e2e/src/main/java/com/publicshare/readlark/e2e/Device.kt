// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.e2e

import android.content.ClipData
import android.content.Context
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import androidx.core.content.FileProvider
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Assert.assertTrue
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.security.MessageDigest

const val APP = "com.appsforlife.readlark"

/** The root of the app's class names and session commands: its code keeps this package (owner, 13 Dec 2026). */
const val CODE = "com.publicshare.readlark"

/** Time for a backgrounded activity to stop and save its state. */
private const val STATE_SAVED_MS = 2_000L

/** The Reader's back button: only the Reader has it (F07 content descriptions). */
const val READER_BACK = "Back to library"
private const val WAIT_MS = 15_000L
private const val COPY_MS = 60_000L
private const val KIB = 1024L
private const val STALE_RETRIES = 3
private const val DAY_MS = 24L * 60 * 60 * 1000

/** Drives the installed app from a separate process, as another app and as the user would. */
@Suppress("TooManyFunctions") // one small verb per thing a test does to the phone
class Device {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    val context: Context = instrumentation.context
    val ui: UiDevice = UiDevice.getInstance(instrumentation)

    fun shell(command: String): String = ui.executeShellCommand(command)

    /** A fresh install as far as the app can tell: no data, no first-run flag. */
    fun clearApp() {
        shell("pm clear $APP")
    }

    fun forceStop() {
        shell("am force-stop $APP")
    }

    /** Waits up to [ms] for [check]; returns whether it came true. */
    fun within(ms: Long, check: () -> Boolean): Boolean {
        val deadline = SystemClock.uptimeMillis() + ms
        while (SystemClock.uptimeMillis() < deadline) {
            if (check()) return true
            SystemClock.sleep(POLL_MS)
        }
        return check()
    }

    /** Starts the app with nothing to restore, as after a fresh install. */
    fun launchFresh(activity: String = "MainActivity", extras: Map<String, String> = emptyMap()) {
        // The launcher's own intent, so that [resume] matches this task's root and brings it back.
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            .setClassName(APP, "$CODE.$activity")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        extras.forEach { (k, v) -> intent.putExtra(k, v) }
        context.startActivity(intent)
    }

    /** Brings back the task that holds [activity], as the launcher or Recents does. */
    fun resume(activity: String = "MainActivity") {
        context.startActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClassName(APP, "$CODE.$activity")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED),
        )
    }

    /**
     * Process death as Android does it to a backgrounded app: Home, then `am kill`, which only kills
     * a process that is safe to kill and keeps its saved state. Fails if the process survives.
     */
    fun killInBackground() {
        ui.pressHome()
        val deadline = SystemClock.uptimeMillis() + WAIT_MS
        while (SystemClock.uptimeMillis() < deadline) {
            shell("am kill $APP")
            if (shell("pidof $APP").isBlank()) return
            SystemClock.sleep(POLL_MS)
        }
        throw AssertionError("$APP is still running after am kill")
    }

    /** Taps what shows [label] as its text or, for an icon button, its content description. */
    fun tap(label: String) {
        waitFor(label)
        (ui.findObject(By.pkg(APP).text(label)) ?: ui.findObject(By.pkg(APP).desc(label))).click()
        ui.waitForIdle()
    }

    /** Debug builds only (F07-AT08): every page render fails while [on]; waits for the hook to close. */
    fun failPages(on: Boolean) = debugHook { it.putExtra("failPages", on) }

    /** Debug builds only (F04-AT06): report [status] as the thermal status; -1 is the phone's own. */
    fun thermal(status: Int) = debugHook { it.putExtra("thermal", status) }

    /**
     * Debug builds only: first run is over, so the app opens on the Library. For tests of other screens;
     * since P4-15 a fresh install opens on ON1 (F11), which FirstRunE2eTest covers.
     */
    fun skipWelcome() {
        debugHook { it.putExtra("firstRunDone", true) }
        forceStop()
    }

    /** Debug builds only (F11-AT05): behave as a 32-bit or a low-RAM phone for the voice gate. */
    fun gate(force32Bit: Boolean, forceLowRam: Boolean) =
        debugHook { it.putExtra("force32Bit", force32Bit).putExtra("forceLowRam", forceLowRam) }

    /** Debug builds only (F10-AT05): the listening time the donation card counts, in seconds. */
    fun setListened(seconds: Long) = debugHook { it.putExtra("listenedS", seconds) }

    /** Debug builds only: downloads a test model of [bytes] and [sha256] from [urls] in order (F05-AT03 to AT05). */
    fun downloadTestModel(urls: List<String>, bytes: Long, sha256: String) = debugHook {
        it.putExtra("downloadUrls", urls.joinToString(","))
            .putExtra("downloadBytes", bytes)
            .putExtra("downloadSha", sha256)
            .putExtra("downloadMobile", true) // an emulator's only network may be metered
    }

    /** Debug builds only: downloads manifest model [id] from its real mirrors. */
    fun downloadModel(id: String) = debugHook { it.putExtra("downloadModel", id).putExtra("downloadMobile", true) }

    /** Debug builds only (F11-AT06): the voices download from [urls] (the local mirror); empty: the real hosts. */
    fun voiceMirrors(urls: List<String>) = debugHook { it.putExtra("voiceMirrors", urls.joinToString(",")) }

    /** A model `scripts/push-models.sh <dir> --stage` put on the device, read from [from] on, through the shell. */
    fun staged(fileName: String, from: Long = 0): java.io.InputStream {
        val path = "/data/local/tmp/readlark-models/$fileName"
        val out = instrumentation.uiAutomation.executeShellCommand("tail -c +${from + 1} $path")
        return android.os.ParcelFileDescriptor.AutoCloseInputStream(out)
    }

    /** The staged copy's size, or -1 if it is not there. */
    fun stagedSize(fileName: String): Long =
        shell("stat -c %s /data/local/tmp/readlark-models/$fileName").trim().toLongOrNull() ?: -1

    /** Bytes under one of the app's private folders (`du`), or -1. Debug builds only (run-as). */
    fun appBytes(path: String): Long =
        shell("run-as $APP du -sk $path").trim().substringBefore('\t').trim().toLongOrNull()?.times(KIB) ?: -1

    /** Debug builds only: cancels the voice download, removing every partial file. */
    fun cancelDownload() = debugHook { it.putExtra("downloadCancel", true) }

    /** Debug builds only (F05-AT06): VO1's "Test again" for [voice] (`kokoro`, `phonon`, `system`). */
    fun benchmark(voice: String) = debugHook { it.putExtra("benchmark", voice) }

    /** The size of an app file, through run-as; -1 when it is not there. Debug builds only. */
    fun appFileSize(path: String): Long = shell("run-as $APP stat -c %s $path").trim().toLongOrNull() ?: -1

    /** Debug builds only (F05-AT07): every natural-voice call fails as a crash while [on]. */
    fun naturalVoiceCrashes(on: Boolean) = debugHook { it.putExtra("voiceCrashes", on) }

    /**
     * Installs a voice model into the app as the download would leave it (A3:
     * `no_backup/models/<sha>/<file>`), from the copy `scripts/push-models.sh <dir> --stage` put on
     * the device. Debug builds only (run-as).
     */
    fun installModel(fileName: String, sha256: String, bytes: Long) {
        val staged = "/data/local/tmp/readlark-models/$fileName"
        // One program per call: this shell does not parse quotes or &&.
        check(staged in shell("ls $staged")) { "stage $fileName first: scripts/push-models.sh <dir> --stage" }
        val dir = "no_backup/models/$sha256"
        val tmp = "$dir/$fileName.tmp"
        shell("run-as $APP mkdir -p $dir")
        shell("run-as $APP cp $staged $tmp")
        // The call can return before cp is done: the rename waits for the whole file, as the install does (I2).
        val whole = within(COPY_MS) { shell("run-as $APP stat -c %s $tmp").trim() == bytes.toString() }
        check(whole) { "model copy incomplete" }
        shell("run-as $APP mv $tmp $dir/$fileName")
        check(shell("run-as $APP stat -c %s $dir/$fileName").trim() == bytes.toString()) { "model not installed" }
    }

    /** The app's private diagnostics log (F10), as text. Debug builds only (run-as). */
    fun diagnostics(): String =
        shell("run-as $APP ls no_backup/diag").lines().filter(String::isNotBlank)
            .joinToString("\n") { shell("run-as $APP cat no_backup/diag/${it.trim()}") }

    /** Seconds of audio ready ahead, from the last `minute` line (§16, once a minute while playing); -1 before one. */
    fun bufferAheadS(): Double = Regex("\\tminute\\t.*buffer_s=([0-9.]+)").findAll(diagnostics())
        .lastOrNull()?.groupValues?.get(1)?.toDouble() ?: -1.0

    /** Debug builds only (UF9): the sleep timer's clock jumps [ms] ahead; 0 puts it back. */
    fun skipTimer(ms: Long) = debugHook { it.putExtra("timerSkipMs", ms) }

    private fun debugHook(extra: (Intent) -> Intent) {
        context.startActivity(
            extra(Intent().setClassName(APP, "$CODE.debug.menu.DebugMenuActivity"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        SystemClock.sleep(POLL_MS)
        val closed = within(WAIT_MS) { "DebugMenuActivity" !in shell("dumpsys activity activities") }
        check(closed) { "debug hook did not close" }
    }

    /** Whether any of the app's text contains [part] (a Text view paragraph is one long text). */
    fun seesText(part: String): Boolean = ui.hasObject(By.pkg(APP).textContains(part))

    /** The Reader is on screen (P4-08d): only it has "Back to library". */
    fun readerShows() = waitFor(READER_BACK)

    /** Whether the Reader is on screen right now. */
    fun readerShown(): Boolean = sees(READER_BACK)

    fun longPress(label: String) {
        // Wait for the text itself: the screen may still be laying out (a mini player docking, P4-08d).
        val target = ui.wait(Until.findObject(By.pkg(APP).text(label)), WAIT_MS)
            ?: throw AssertionError("no \"$label\" to long-press")
        target.longClick()
        ui.waitForIdle()
    }

    /**
     * Process death while the media service is still in the foreground (it stays so for a while
     * after a pause, F03), where `am kill` cannot reach it: the app's own uid kills it, as the
     * system would under memory pressure. Debug builds only (run-as).
     */
    fun killProcess() {
        // Only once the activity has stopped and saved its state, as before any background kill.
        check(within(WAIT_MS) { foreground() != APP }) { "$APP is still in the foreground" }
        SystemClock.sleep(STATE_SAVED_MS)
        val pid = shell("pidof $APP").trim()
        check(pid.isNotEmpty()) { "$APP is not running" }
        shell("run-as $APP kill -9 $pid")
        check(within(WAIT_MS) { shell("pidof $APP").isBlank() }) { "$APP is still running after kill -9" }
    }

    /**
     * Puts [count] books ("E2E book 01"…) in the Library through the debug menu's seed hook
     * (debug builds only), then waits for it to close.
     */
    fun seedBooks(count: Int) {
        context.startActivity(
            Intent().setClassName(APP, "$CODE.debug.menu.DebugMenuActivity").putExtra("seedBooks", count)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        SystemClock.sleep(POLL_MS)
        val deadline = SystemClock.uptimeMillis() + WAIT_MS
        while (SystemClock.uptimeMillis() < deadline) {
            if ("DebugMenuActivity" !in shell("dumpsys activity activities")) return
            SystemClock.sleep(POLL_MS)
        }
        throw AssertionError("seeding $count books did not finish")
    }

    /**
     * The title of the route on screen (P2 placeholders tag it), once navigation has settled: during
     * a transition both screens' titles exist, so this waits for exactly one.
     */
    fun routeTitle(): String? {
        val deadline = SystemClock.uptimeMillis() + WAIT_MS
        while (SystemClock.uptimeMillis() < deadline) {
            val titles = ui.findObjects(By.pkg(APP).res(ROUTE_TITLE))
            // The node can leave between finding and reading it while a transition ends.
            val text = if (titles.size == 1) runCatching { titles.single().text }.getOrNull() else null
            if (text != null) return text
            SystemClock.sleep(POLL_MS)
        }
        return null
    }

    /**
     * Waits until the route on screen is [title]. Right after a tap the old screen can still be the
     * only one, so reading [routeTitle] once is not enough. Returns what was last seen.
     */
    fun waitForRoute(title: String): String? {
        val deadline = SystemClock.uptimeMillis() + WAIT_MS
        var seen = routeTitle()
        while (seen != title && SystemClock.uptimeMillis() < deadline) {
            SystemClock.sleep(POLL_MS)
            seen = routeTitle()
        }
        return seen
    }

    /** Whether the sheet whose code starts [code] (for example "speed") is open. */
    fun sheetOpen(code: String): Boolean = ui.wait(Until.hasObject(By.pkg(APP).res("sheet-$code")), WAIT_MS)

    fun sheetGone(code: String): Boolean = ui.wait(Until.gone(By.pkg(APP).res("sheet-$code")), WAIT_MS)

    fun gone(text: String): Boolean = ui.wait(Until.gone(By.pkg(APP).text(text)), WAIT_MS)

    /** Scrolls the route's list partway down, to a place that is not a row boundary by chance. */
    fun scrollSome() {
        val list = ui.findObject(By.pkg(APP).scrollable(true))
        list.scroll(androidx.test.uiautomator.Direction.DOWN, SCROLL_PART)
        list.scroll(androidx.test.uiautomator.Direction.DOWN, SCROLL_PART / 2)
        ui.waitForIdle()
    }

    /** The top-most row starting [prefix] on screen and where its visible part starts, in pixels. */
    @Suppress("SwallowedException") // a stale row is expected while the list redraws; the rows are read again
    fun topRow(prefix: String = ROW): Pair<String, Int> {
        ui.wait(Until.hasObject(By.pkg(APP).textStartsWith(prefix)), WAIT_MS)
        // A row redrawn between finding and reading it goes stale: read the rows again.
        repeat(STALE_RETRIES) {
            try {
                val rows = ui.findObjects(By.pkg(APP).textStartsWith(prefix)).map { it.text to it.visibleBounds.top }
                return rows.minBy { it.second }
            } catch (e: androidx.test.uiautomator.StaleObjectException) {
                SystemClock.sleep(POLL_MS)
            }
        }
        error("rows kept changing while read")
    }

    /** Taps the launcher icon. Named, because debug builds have a second launcher entry (the demo menu). */
    fun launch() {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            .setClassName(APP, "$CODE.MainActivity")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        context.startActivity(intent)
    }

    /** Writes [bytes] into our own files and returns a content URI for it, as a file manager would. */
    fun file(name: String, bytes: ByteArray): Uri {
        val dir = File(context.filesDir, "shared").apply { mkdirs() }
        File(dir, name).writeBytes(bytes)
        return FileProvider.getUriForFile(context, "${context.packageName}.files", File(dir, name))
    }

    fun deleteSharedFiles() {
        File(context.filesDir, "shared").deleteRecursively()
    }

    /** Share (ACTION_SEND) a file to Readlark with a temporary read grant, like any app's share sheet. */
    fun shareFile(uri: Uri, mime: String) = start(
        Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri)
            .also { it.clipData = ClipData.newRawUri("", uri) }
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
    )

    /** Open with (ACTION_VIEW). */
    fun openWith(uri: Uri, mime: String) = start(
        Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
    )

    fun shareText(text: String) =
        start(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text))

    private fun start(intent: Intent) {
        context.startActivity(intent.setPackage(APP).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Waits for [text]; on failure saves a screenshot to our files (pulled by the runner) for the report. */
    fun waitFor(text: String) {
        val deadline = SystemClock.uptimeMillis() + WAIT_MS
        while (SystemClock.uptimeMillis() < deadline) {
            if (sees(text)) return
            SystemClock.sleep(POLL_MS)
        }
        val shot = File(context.getExternalFilesDir(null), "failure-${System.currentTimeMillis()}.png")
        ui.takeScreenshot(shot)
        throw AssertionError("\"$text\" did not appear; screen saved to $shot")
    }

    /** Whether [text] shows, as text or as an icon's content description. */
    fun sees(text: String): Boolean = ui.hasObject(By.pkg(APP).text(text)) || ui.hasObject(By.pkg(APP).desc(text))

    /**
     * [megabytes] of listening cache for [docSha]: one real segment, written and committed through
     * the segment store by the debug menu's hook (F02-AT02). Waits for the hook to finish.
     */
    fun addCache(docSha: String, megabytes: Int) {
        context.startActivity(
            Intent().setClassName(APP, "$CODE.debug.menu.DebugMenuActivity")
                .putExtra("cacheDoc", docSha).putExtra("cacheMb", megabytes)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        // Done when the committed .wav exists: the hook writes a .tmp and renames it last (I2).
        val committed = within(WAIT_MS * 2) { ".wav" in shell("run-as $APP ls no_backup/segments/$docSha") }
        assertTrue("cache written", committed)
    }

    /** Whether [path] (relative to the app's data folder) exists, through run-as. */
    fun appPathExists(path: String): Boolean {
        // One program, no quotes: this shell passes `sh -c '...'` on in pieces, so a quoted test was
        // always false (found in P5-01). stat prints the type, or an error when the path is not there.
        val out = shell("run-as $APP stat -c %F $path")
        return out.isNotBlank() && "No such file" !in out
    }

    fun deleteAppPath(path: String) {
        shell("run-as $APP rm -rf $path")
    }

    /** The package in front: the system file picker is `documentsui`. */
    fun foreground(): String = ui.currentPackageName.orEmpty()

    /** The app's own copies in `noBackupFilesDir/library` (A3), read through run-as (debug builds only). */
    fun libraryFiles(): List<String> =
        shell("run-as $APP ls no_backup/library").lines().map { it.trim() }.filter { it.endsWith(".pdf") }

    fun librarySha(name: String): String =
        shell("run-as $APP sha256sum no_backup/library/$name").substringBefore(' ').trim()

    /**
     * Moves the wall clock by [days] (F01-AT03). First `time_detector set_time_state_for_tests`, which
     * works as the shell user without root on newer Android (checked on API 36 and 37); otherwise
     * `su` with a UTC time, which works on userdebug images such as Google APIs ones (checked on
     * API 28; `date @seconds` there applies the time zone the wrong way). Fails the test if the
     * clock did not move, so it never passes without the 24 h step.
     */
    fun moveClock(days: Int) {
        val target = System.currentTimeMillis() + days * DAY_MS
        shell(
            "cmd time_detector set_time_state_for_tests --unix_epoch_time $target " +
                "--user_should_confirm_time false --elapsed_realtime ${SystemClock.elapsedRealtime()}",
        )
        if (!clockNear(target)) {
            val utc = SimpleDateFormat("MMddHHmmyyyy.ss", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
            shell("su 0 date -u ${utc.format(Date(target))}")
        }
        val off = System.currentTimeMillis() - target
        assertTrue("clock did not move (off by $off ms)", clockNear(target))
    }

    private fun clockNear(target: Long) = kotlin.math.abs(System.currentTimeMillis() - target) < CLOCK_SLACK_MS

    companion object {
        private const val CLOCK_SLACK_MS = 60_000L
        private const val POLL_MS = 250L
        private const val SCROLL_PART = 0.6f
        private const val ROUTE_TITLE = "route-title" // ROUTE_TITLE_TAG in :app
        const val ROW = "Placeholder row " // placeholder_row in :app
        const val BOOK = "E2E book " // the debug seed hook's titles
    }
}

fun sha256(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

/** A small valid PDF with one line of text. Import only needs the header today (P4-04 parses it). */
fun samplePdf(marker: String): ByteArray {
    val content = "BT /F1 12 Tf 72 720 Td ($marker) Tj ET"
    val objects = listOf(
        "<< /Type /Catalog /Pages 2 0 R >>",
        "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
        "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Contents 4 0 R " +
            "/Resources << /Font << /F1 5 0 R >> >> >>",
        "<< /Length ${content.length} >>\nstream\n$content\nendstream",
        "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>",
    )
    val out = StringBuilder("%PDF-1.4\n")
    val offsets = objects.mapIndexed { i, body ->
        out.length.also { out.append("${i + 1} 0 obj\n$body\nendobj\n") }
    }
    val xref = out.length
    out.append("xref\n0 ${objects.size + 1}\n0000000000 65535 f \n")
    offsets.forEach { out.append("%010d 00000 n \n".format(it)) }
    out.append("trailer\n<< /Size ${objects.size + 1} /Root 1 0 R >>\nstartxref\n$xref\n%%EOF\n")
    return out.toString().toByteArray(Charsets.US_ASCII)
}

/** A one-page PDF that needs a password to open (F01-AT06), written with PdfBox. */
fun lockedPdf(context: Context): ByteArray {
    PDFBoxResourceLoader.init(context)
    val out = java.io.ByteArrayOutputStream()
    PDDocument().use { doc ->
        val page = PDPage()
        doc.addPage(page)
        PDPageContentStream(doc, page).use { text ->
            text.beginText()
            text.setFont(PDType1Font.HELVETICA, LOCKED_FONT)
            text.newLineAtOffset(LOCKED_MARGIN, LOCKED_TOP)
            text.showText("Signed in March.")
            text.endText()
        }
        val policy = StandardProtectionPolicy("owner-secret", "open-sesame", AccessPermission())
        policy.encryptionKeyLength = LOCKED_KEY_BITS
        doc.protect(policy)
        doc.save(out)
    }
    return out.toByteArray()
}

private const val LOCKED_FONT = 12f
private const val LOCKED_MARGIN = 72f
private const val LOCKED_TOP = 720f
private const val LOCKED_KEY_BITS = 128
