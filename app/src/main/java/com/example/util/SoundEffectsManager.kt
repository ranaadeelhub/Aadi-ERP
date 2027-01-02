package com.example.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.runtime.staticCompositionLocalOf
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Selectable offline synthesized UI sound presets.
 * Requires no external audio assets or runtime permissions.
 */
enum class AppSoundEffect(
    val id: String,
    val labelEn: String,
    val labelUr: String,
    val descEn: String,
    val descUr: String,
) {
    OFF(
        id = "off",
        labelEn = "Silent (Off)",
        labelUr = "خاموش (بند)",
        descEn = "No button or action sounds",
        descUr = "کوئی آواز نہیں چلے گی",
    ),
    SOFT_POP(
        id = "soft_pop",
        labelEn = "Soft Pop",
        labelUr = "نرم پاپ",
        descEn = "Smooth modern tap pop",
        descUr = "ہلکا اور جدید کلک",
    ),
    CRYSTAL_CHIME(
        id = "crystal_chime",
        labelEn = "Crystal Chime",
        labelUr = "کرسٹل گھنٹی",
        descEn = "Bright airy glass chime",
        descUr = "صاف اور میٹھی گھنٹی",
    ),
    CASH_DING(
        id = "cash_ding",
        labelEn = "Cash Ding",
        labelUr = "کیش ڈنگ",
        descEn = "Crisp finance register tone",
        descUr = "فنانس اور کیش جیسی ٹن",
    ),
    WARM_CLICK(
        id = "warm_click",
        labelEn = "Warm Click",
        labelUr = "نرم کلک",
        descEn = "Subtle tactile wood tick",
        descUr = "پرسکون اور ہلکا ٹک",
    ),
    GENTLE_PULSE(
        id = "gentle_pulse",
        labelEn = "Gentle Pulse",
        labelUr = "دھیمی دھن",
        descEn = "Calm rounded harmonic pulse",
        descUr = "دھیما اور نرم سُر",
    ),
    RETRO_BEEP(
        id = "retro_beep",
        labelEn = "Classic Beep",
        labelUr = "کلاسک بیپ",
        descEn = "Clear crisp confirmation beep",
        descUr = "واضح اور تیز بیپ",
    );

    companion object {
        fun fromId(id: String?): AppSoundEffect {
            if (id.isNullOrBlank()) return SOFT_POP
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: SOFT_POP
        }

        val selectablePresets: List<AppSoundEffect> get() = entries.toList()
    }
}

enum class AppSoundEvent {
    TAP,
    SAVE,
    DELETE,
    RESTORE,
    SUCCESS,
    ERROR,
    MONEY_IN,
    MONEY_OUT,
    TRANSFER,
    SWITCH_TAB,
}

interface AppSoundController {
    val enabled: Boolean
    val selectedSound: AppSoundEffect
    fun play(event: AppSoundEvent = AppSoundEvent.TAP)
    fun preview(effect: AppSoundEffect)
    fun playTap() = play(AppSoundEvent.TAP)
    fun playSave() = play(AppSoundEvent.SAVE)
    fun playDelete() = play(AppSoundEvent.DELETE)
    fun playRestore() = play(AppSoundEvent.RESTORE)
    fun playSuccess() = play(AppSoundEvent.SUCCESS)
    fun playError() = play(AppSoundEvent.ERROR)
    fun playMoneyIn() = play(AppSoundEvent.MONEY_IN)
    fun playMoneyOut() = play(AppSoundEvent.MONEY_OUT)
    fun playTransfer() = play(AppSoundEvent.TRANSFER)
    fun playSwitch() = play(AppSoundEvent.SWITCH_TAB)
}

object NoOpAppSoundController : AppSoundController {
    override val enabled: Boolean = false
    override val selectedSound: AppSoundEffect = AppSoundEffect.OFF
    override fun play(event: AppSoundEvent) = Unit
    override fun preview(effect: AppSoundEffect) = Unit
}

val LocalAppSound = staticCompositionLocalOf<AppSoundController> { NoOpAppSoundController }

class AndroidAppSoundController(
    context: Context?,
    override val enabled: Boolean,
    override val selectedSound: AppSoundEffect,
) : AppSoundController {
    private val appContext = context?.applicationContext

    override fun play(event: AppSoundEvent) {
        if (!enabled || selectedSound == AppSoundEffect.OFF) return
        if (appContext == null) return
        SoundEffectsEngine.play(selectedSound, event)
    }

    override fun preview(effect: AppSoundEffect) {
        if (effect == AppSoundEffect.OFF) return
        if (appContext == null) return
        SoundEffectsEngine.play(effect, AppSoundEvent.SUCCESS)
    }
}

object SoundEffectsEngine {
    private const val SAMPLE_RATE = 44100
    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "batvio-sound-fx").apply { isDaemon = true }
    }

    fun play(effect: AppSoundEffect, event: AppSoundEvent) {
        if (effect == AppSoundEffect.OFF) return
        runCatching {
            executor.execute {
                runCatching {
                    val samples = synthesize(effect, event)
                    playPcm(samples)
                }
            }
        }
    }

    internal fun synthesize(effect: AppSoundEffect, event: AppSoundEvent): ShortArray {
        return when (event) {
            AppSoundEvent.DELETE -> synthesizeTwoTone(
                startHz = baseFrequency(effect) * 0.92,
                endHz = baseFrequency(effect) * 0.52,
                durationMs = 120,
                volume = 0.30,
                decayRate = 9.0,
            )
            AppSoundEvent.ERROR -> synthesizeTwoTone(
                startHz = 310.0,
                endHz = 215.0,
                durationMs = 135,
                volume = 0.30,
                decayRate = 8.0,
            )
            AppSoundEvent.MONEY_IN -> {
                val base = baseFrequency(effect)
                synthesizeArpeggio(
                    freq1 = base * 1.12,
                    freq2 = base * 1.68,
                    noteMs = 52,
                    volume = 0.34,
                )
            }
            AppSoundEvent.MONEY_OUT -> synthesizeTwoTone(
                startHz = baseFrequency(effect) * 1.05,
                endHz = baseFrequency(effect) * 0.68,
                durationMs = 115,
                volume = 0.32,
                decayRate = 10.0,
            )
            AppSoundEvent.TRANSFER -> {
                val base = baseFrequency(effect)
                val part1 = synthesizeSweep(base * 0.85, base * 1.25, 58, 0.28, 10.0)
                val part2 = synthesizeSweep(base * 1.25, base * 1.05, 58, 0.28, 10.0)
                part1 + part2
            }
            AppSoundEvent.SWITCH_TAB -> synthesizeSweep(
                startHz = baseFrequency(effect) * 0.90,
                endHz = baseFrequency(effect) * 1.18,
                durationMs = 46,
                volume = 0.26,
                decayRate = 20.0,
            )
            AppSoundEvent.SAVE, AppSoundEvent.SUCCESS, AppSoundEvent.RESTORE -> {
                val base = baseFrequency(effect)
                val second = if (effect == AppSoundEffect.CASH_DING) base * 1.5 else base * 1.25
                synthesizeArpeggio(
                    freq1 = base,
                    freq2 = second,
                    noteMs = 58,
                    volume = 0.32,
                )
            }
            AppSoundEvent.TAP -> when (effect) {
                AppSoundEffect.SOFT_POP -> synthesizeSweep(
                    startHz = 420.0,
                    endHz = 760.0,
                    durationMs = 58,
                    volume = 0.28,
                    decayRate = 18.0,
                )
                AppSoundEffect.CRYSTAL_CHIME -> synthesizeHarmonic(
                    freqHz = 1046.5,
                    overtoneHz = 2093.0,
                    durationMs = 110,
                    volume = 0.25,
                    decayRate = 11.0,
                )
                AppSoundEffect.CASH_DING -> synthesizeHarmonic(
                    freqHz = 1318.5,
                    overtoneHz = 2637.0,
                    durationMs = 115,
                    volume = 0.27,
                    decayRate = 10.0,
                )
                AppSoundEffect.WARM_CLICK -> synthesizeSweep(
                    startHz = 560.0,
                    endHz = 240.0,
                    durationMs = 42,
                    volume = 0.28,
                    decayRate = 28.0,
                )
                AppSoundEffect.GENTLE_PULSE -> synthesizeHarmonic(
                    freqHz = 523.25,
                    overtoneHz = 783.99,
                    durationMs = 95,
                    volume = 0.24,
                    decayRate = 12.0,
                )
                AppSoundEffect.RETRO_BEEP -> synthesizeSquareSoft(
                    freqHz = 880.0,
                    durationMs = 55,
                    volume = 0.22,
                )
                AppSoundEffect.OFF -> ShortArray(0)
            }
        }
    }

    private fun baseFrequency(effect: AppSoundEffect): Double = when (effect) {
        AppSoundEffect.SOFT_POP -> 523.25
        AppSoundEffect.CRYSTAL_CHIME -> 987.77
        AppSoundEffect.CASH_DING -> 1046.50
        AppSoundEffect.WARM_CLICK -> 440.00
        AppSoundEffect.GENTLE_PULSE -> 587.33
        AppSoundEffect.RETRO_BEEP -> 783.99
        AppSoundEffect.OFF -> 523.25
    }

    private fun synthesizeSweep(
        startHz: Double,
        endHz: Double,
        durationMs: Int,
        volume: Double,
        decayRate: Double,
    ): ShortArray {
        val count = (SAMPLE_RATE * durationMs) / 1000
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / count.coerceAtLeast(1)
            val freq = startHz + (endHz - startHz) * t
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val fadeIn = (i / (SAMPLE_RATE * 0.004)).coerceIn(0.0, 1.0)
            val env = fadeIn * exp(-decayRate * t)
            out[i] = (sin(phase) * env * volume * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun synthesizeHarmonic(
        freqHz: Double,
        overtoneHz: Double,
        durationMs: Int,
        volume: Double,
        decayRate: Double,
    ): ShortArray {
        val count = (SAMPLE_RATE * durationMs) / 1000
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val norm = i.toDouble() / count.coerceAtLeast(1)
            val fadeIn = (i / (SAMPLE_RATE * 0.005)).coerceIn(0.0, 1.0)
            val env = fadeIn * exp(-decayRate * norm)
            val wave = 0.72 * sin(2.0 * PI * freqHz * t) + 0.28 * sin(2.0 * PI * overtoneHz * t)
            out[i] = (wave * env * volume * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun synthesizeTwoTone(
        startHz: Double,
        endHz: Double,
        durationMs: Int,
        volume: Double,
        decayRate: Double,
    ): ShortArray = synthesizeSweep(startHz, endHz, durationMs, volume, decayRate)

    private fun synthesizeArpeggio(
        freq1: Double,
        freq2: Double,
        noteMs: Int,
        volume: Double,
    ): ShortArray {
        val part1 = synthesizeHarmonic(freq1, freq1 * 2.0, noteMs, volume * 0.9, 9.0)
        val part2 = synthesizeHarmonic(freq2, freq2 * 2.0, noteMs + 45, volume, 8.5)
        return part1 + part2
    }

    private fun synthesizeSquareSoft(
        freqHz: Double,
        durationMs: Int,
        volume: Double,
    ): ShortArray {
        val count = (SAMPLE_RATE * durationMs) / 1000
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val norm = i.toDouble() / count.coerceAtLeast(1)
            val fadeIn = (i / (SAMPLE_RATE * 0.004)).coerceIn(0.0, 1.0)
            val fadeOut = ((count - i) / (SAMPLE_RATE * 0.010)).coerceIn(0.0, 1.0)
            val raw = sin(2.0 * PI * freqHz * t) + 0.30 * sin(2.0 * PI * freqHz * 3.0 * t)
            val env = fadeIn * fadeOut * (1.0 - 0.3 * norm)
            out[i] = (raw * env * volume * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun playPcm(samples: ShortArray) {
        if (samples.isEmpty()) return
        val byteCount = samples.size * 2
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(byteCount)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        try {
            track.write(samples, 0, samples.size)
            track.play()
            val sleepMs = (samples.size * 1000L / SAMPLE_RATE) + 40L
            Thread.sleep(sleepMs.coerceIn(60L, 450L))
        } finally {
            runCatching { track.stop() }
            runCatching { track.release() }
        }
    }
}
