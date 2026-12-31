package com.demonlab.lune.audio

import android.media.audiofx.AudioEffect
import android.media.audiofx.DynamicsProcessing
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi

class DynamicsEffect {
    private var dynamics: AudioEffect? = null
    private var secondaryDynamics: AudioEffect? = null
    private var currentPreset: Int = 0

    fun setup(sessionId: Int, isSecondary: Boolean, preset: Int) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        release(isSecondary)
        currentPreset = preset
        if (sessionId <= 0) return

        try {
            val effect = createDynamics(sessionId) ?: return
            if (isSecondary) {
                secondaryDynamics = effect
            } else {
                dynamics = effect
            }
            applyPreset(effect, preset)
        } catch (t: Throwable) {
            Log.e(TAG, "Error setting up DynamicsProcessing on session $sessionId", t)
        }
    }

    fun setPreset(preset: Int) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        currentPreset = preset
        applyPresetIfSupported(dynamics, preset)
        applyPresetIfSupported(secondaryDynamics, preset)
    }

    fun handover() {
        try {
            dynamics?.release()
        } catch (t: Throwable) {
            Log.w(TAG, "Error releasing primary DynamicsProcessing on handover", t)
        }
        dynamics = secondaryDynamics
        secondaryDynamics = null
    }

    fun release(isSecondary: Boolean = false) {
        try {
            if (isSecondary) {
                secondaryDynamics?.release()
                secondaryDynamics = null
            } else {
                dynamics?.release()
                dynamics = null
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Error releasing DynamicsProcessing (secondary=$isSecondary)", t)
        }
    }

    fun releaseAll() {
        release(false)
        release(true)
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun applyPresetIfSupported(effect: AudioEffect?, preset: Int) {
        val dp = effect as? DynamicsProcessing ?: return
        applyPreset(dp, preset)
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun createDynamics(sessionId: Int): DynamicsProcessing? {
        return try {
            val config = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                CHANNEL_COUNT,
                false, 0, // Pre-EQ desactivado (Lune usa su propio Equalizer)
                true, MBC_BAND_COUNT, // Compresor multibanda: graves, medios y agudos
                false, 0, // Post-EQ desactivado
                true // Limitador de salida para proteger contra saturación
            ).build()
            DynamicsProcessing(0, sessionId, config)
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to instantiate DynamicsProcessing", t)
            null
        }
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun applyPreset(dp: DynamicsProcessing, preset: Int) {
        try {
            if (preset == 0) {
                dp.enabled = false
                return
            }

            val profile = when (preset) {
                1 -> PresetProfile( // Light: control suave de picos sin alterar la naturalidad
                    inputGainDb = 0f,
                    lowAttackMs = 20f, midAttackMs = 15f, highAttackMs = 10f,
                    releaseMs = 120f,
                    ratio = 1.6f,
                    thresholdDb = -18f,
                    kneeWidthDb = 6f,
                    preGainDb = 0f,
                    postGainDb = 1.0f,
                    limiterAttackMs = 2.0f,
                    limiterReleaseMs = 60f,
                    limiterThresholdDb = -0.5f
                )
                2 -> PresetProfile( // Medium: más cuerpo y presencia general
                    inputGainDb = 0f,
                    lowAttackMs = 15f, midAttackMs = 10f, highAttackMs = 6f,
                    releaseMs = 100f,
                    ratio = 2.5f,
                    thresholdDb = -24f,
                    kneeWidthDb = 8f,
                    preGainDb = 0f,
                    postGainDb = 2.5f,
                    limiterAttackMs = 1.5f,
                    limiterReleaseMs = 70f,
                    limiterThresholdDb = -1.0f
                )
                3 -> PresetProfile( // Strong: nivelación marcada para ruido ambiente o temas dispares
                    inputGainDb = 1.0f,
                    lowAttackMs = 10f, midAttackMs = 6f, highAttackMs = 4f,
                    releaseMs = 90f,
                    ratio = 4.0f,
                    thresholdDb = -32f,
                    kneeWidthDb = 10f,
                    preGainDb = 1.0f,
                    postGainDb = 4.5f,
                    limiterAttackMs = 1.0f,
                    limiterReleaseMs = 80f,
                    limiterThresholdDb = -1.5f
                )
                4 -> PresetProfile( // Night: rango muy comprimido para escuchar bajo sin sobresaltos
                    inputGainDb = 2.0f,
                    lowAttackMs = 8f, midAttackMs = 4f, highAttackMs = 3f,
                    releaseMs = 140f,
                    ratio = 6.5f,
                    thresholdDb = -42f,
                    kneeWidthDb = 12f,
                    preGainDb = 2.0f,
                    postGainDb = 5.5f,
                    limiterAttackMs = 1.0f,
                    limiterReleaseMs = 120f,
                    limiterThresholdDb = -3.0f
                )
                else -> PresetProfile(
                    inputGainDb = 0f,
                    lowAttackMs = 20f, midAttackMs = 15f, highAttackMs = 10f,
                    releaseMs = 120f,
                    ratio = 1.6f,
                    thresholdDb = -18f,
                    kneeWidthDb = 6f,
                    preGainDb = 0f,
                    postGainDb = 1.0f,
                    limiterAttackMs = 2.0f,
                    limiterReleaseMs = 60f,
                    limiterThresholdDb = -0.5f
                )
            }

            val mbc = DynamicsProcessing.Mbc(true, true, MBC_BAND_COUNT).apply {
                setBand(
                    0,
                    DynamicsProcessing.MbcBand(
                        true, 250f,
                        profile.lowAttackMs, profile.releaseMs,
                        profile.ratio, profile.thresholdDb, profile.kneeWidthDb,
                        NOISE_GATE_THRESHOLD_DB, EXPANDER_RATIO,
                        profile.preGainDb, profile.postGainDb
                    )
                )
                setBand(
                    1,
                    DynamicsProcessing.MbcBand(
                        true, 3500f,
                        profile.midAttackMs, profile.releaseMs,
                        profile.ratio, profile.thresholdDb, profile.kneeWidthDb,
                        NOISE_GATE_THRESHOLD_DB, EXPANDER_RATIO,
                        profile.preGainDb, profile.postGainDb
                    )
                )
                setBand(
                    2,
                    DynamicsProcessing.MbcBand(
                        true, 20000f,
                        profile.highAttackMs, profile.releaseMs,
                        profile.ratio, profile.thresholdDb, profile.kneeWidthDb,
                        NOISE_GATE_THRESHOLD_DB, EXPANDER_RATIO,
                        profile.preGainDb, profile.postGainDb
                    )
                )
            }

            val limiter = DynamicsProcessing.Limiter(
                true,
                true,
                0, // Enlaza L y R para mantener estable la imagen estéreo
                profile.limiterAttackMs,
                profile.limiterReleaseMs,
                LIMITER_RATIO,
                profile.limiterThresholdDb,
                0f
            )

            dp.setInputGainAllChannelsTo(profile.inputGainDb)
            dp.setMbcAllChannelsTo(mbc)
            dp.setLimiterAllChannelsTo(limiter)
            dp.enabled = true
        } catch (t: Throwable) {
            Log.e(TAG, "Error applying DynamicsProcessing preset $preset", t)
        }
    }

    private data class PresetProfile(
        val inputGainDb: Float,
        val lowAttackMs: Float,
        val midAttackMs: Float,
        val highAttackMs: Float,
        val releaseMs: Float,
        val ratio: Float,
        val thresholdDb: Float,
        val kneeWidthDb: Float,
        val preGainDb: Float,
        val postGainDb: Float,
        val limiterAttackMs: Float,
        val limiterReleaseMs: Float,
        val limiterThresholdDb: Float
    )

    companion object {
        private const val TAG = "DynamicsEffect"
        private const val CHANNEL_COUNT = 2
        private const val MBC_BAND_COUNT = 3
        private const val NOISE_GATE_THRESHOLD_DB = -90f
        private const val EXPANDER_RATIO = 1f
        private const val LIMITER_RATIO = 10f

        val presetNames = listOf("None", "Light", "Medium", "Strong", "Night")
        val presetValues = listOf(0, 1, 2, 3, 4)
    }
}