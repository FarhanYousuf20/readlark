// SPDX-License-Identifier: Apache-2.0
package com.publicshare.readlark.tts.api

import kotlinx.coroutines.CancellationException

/** One engine the app can use, in ladder order (ARCHITECTURE §11.1). */
interface EngineProvider {
    val engineId: EngineId

    /**
     * The voice the listener hears. Rungs that share it (Kokoro on the GPU, then on the CPU) step
     * between each other silently (§11.5); a change of voice comes with a notice.
     */
    val voice: String get() = engineId.value

    /** The app and model version a crash count belongs to (§11.4): an update starts it clean. */
    val version: String get() = ""

    /**
     * The model's fingerprint, known before [create] (a natural voice's SHA-256), so its measured rate
     * can be read without starting it; null when only a started engine knows it (the phone's voice).
     */
    val fingerprint: String? get() = null

    /** Whether this engine can run on this phone now (§11.2 gate, and for the system voice an offline voice). */
    suspend fun isAvailable(): Boolean

    /** A ready engine; the caller closes it. Throws if the engine cannot start (E-TTS-01). */
    suspend fun create(): Synthesizer
}

/** Why the voice is not the best one this phone has (F05 "Engine fell back"). */
enum class FellBack {
    /** E-TTS-01: a better voice could not start. */
    START_FAILED,

    /** E-TTS-02: a better voice crashed twice in a row. */
    CRASHED,
}

/** What the registry found (F05). */
sealed interface EngineChoice {
    /** [fellBack] is set when a different, better voice was passed over (a notice is due, §11.5). */
    data class Ready(val synthesizer: Synthesizer, val fellBack: FellBack? = null) : EngineChoice

    /** E-TTS-03: no engine at all, not even a system voice. */
    data object NoEngine : EngineChoice
}

/**
 * The engine ladder (§11.1): Kokoro GPU, Kokoro CPU, Phonon, system voice. The first available
 * provider that is not stepped down (§11.4) and starts wins. Every engine it hands out is wrapped
 * in a [GuardedSynthesizer], so its crashes are counted.
 */
class EngineRegistry(
    /** In ladder order. */
    val providers: List<EngineProvider>,
    private val ledger: CrashLedger? = null,
) {
    /**
     * Voices ([EngineProvider.voice]) being removed (F05 Remove): passed over without a notice, so
     * the book can switch away from one before its files go. The last rung is never withheld.
     */
    @Volatile var withheld: Set<String> = emptySet()

    /**
     * The first rung that [accept]s, is not stepped down and starts. A rung [accept] turns down is
     * passed over without a notice (F05: not the default voice here, which is no failure); the last
     * rung is never turned down. See [DefaultVoice].
     */
    suspend fun best(accept: suspend (EngineProvider) -> Boolean = { true }): EngineChoice {
        val ready = providers.filterIndexed { i, provider ->
            (i == providers.lastIndex || provider.voice !in withheld) && provider.isAvailable()
        }
        var fellBack: FellBack? = null
        var passedVoice: String? = null
        for ((i, provider) in ready.withIndex()) {
            val last = i == ready.lastIndex
            if (!last && !accept(provider)) continue
            // The last rung (the phone's voice) is never stepped down: below it there is nothing.
            val stepped = !last && ledger?.steppedDown(provider.engineId, provider.version) == true
            val synth = if (stepped) null else start(provider)
            if (synth != null) {
                // §11.5: GPU to CPU keeps the voice, so no notice.
                val notice = fellBack.takeIf { passedVoice != null && passedVoice != provider.voice }
                return EngineChoice.Ready(guard(provider, synth, canRetire = !last), notice)
            }
            fellBack = fellBack ?: if (stepped) FellBack.CRASHED else FellBack.START_FAILED
            passedVoice = passedVoice ?: provider.voice
        }
        return EngineChoice.NoEngine
    }

    suspend fun available(): List<EngineId> = providers.filter { it.isAvailable() }.map { it.engineId }

    /** Whether [provider] is stepped down for crashes (§11.4). */
    fun steppedDown(provider: EngineProvider): Boolean =
        ledger?.steppedDown(provider.engineId, provider.version) == true

    /** Starts [provider] on its own (the benchmark), its crashes counted as in any use; null if it cannot. */
    suspend fun open(provider: EngineProvider): Synthesizer? =
        start(provider)?.let { guard(provider, it, canRetire = true) }

    /**
     * Starts [provider]; null if it cannot (E-TTS-01, whatever was thrown; its message may hold paths).
     * The start is inside §11.4's crash marker too (crash and ANR audit, 9 Dec 2026): a native crash while
     * a model loads (a GPU driver, say) kills the process before any code can count it, and without the
     * marker the same engine would crash again at every load and every app start. Running out of memory
     * loading a model is a failed start, not a crash.
     */
    @Suppress("SwallowedException", "TooGenericExceptionCaught")
    private suspend fun start(provider: EngineProvider): Synthesizer? {
        ledger?.before(provider.engineId, provider.version)
        return try {
            provider.create()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        } catch (e: LinkageError) {
            null // a native library that will not load
        } catch (e: OutOfMemoryError) {
            null // the model did not fit; the next rung is smaller
        } finally {
            ledger?.after(provider.engineId, provider.version, crashed = false, count = false) // no native crash
        }
    }

    private fun guard(provider: EngineProvider, synth: Synthesizer, canRetire: Boolean): Synthesizer =
        ledger?.let { GuardedSynthesizer(synth, it, provider.version, canRetire) } ?: synth
}
