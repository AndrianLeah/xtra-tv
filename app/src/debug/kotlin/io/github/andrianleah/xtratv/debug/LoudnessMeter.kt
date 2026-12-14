package io.github.andrianleah.xtratv.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.audiofx.Visualizer
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.log10
import kotlin.math.pow

/**
 * Debug builds only, for tuning even volume (Plan 9): the level of what the TV plays (the output mix, after the
 * levelling), once a second and as a mean over the run, under `XtraTvLoudness`. Needs RECORD_AUDIO granted with
 * `pm grant`. `am broadcast -n <package>/io.github.andrianleah.xtratv.debug.LoudnessMeter --ei seconds 60 --es label quiet`.
 */
class LoudnessMeter : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val seconds = intent.getIntExtra("seconds", 60)
        val label = intent.getStringExtra("label") ?: "run"
        job?.cancel()
        job = scope.launch { measure(seconds, label) }
    }

    private suspend fun measure(seconds: Int, label: String) {
        val visualizer = try {
            Visualizer(0).apply {
                measurementMode = Visualizer.MEASUREMENT_MODE_PEAK_RMS
                enabled = true
            }
        } catch (e: RuntimeException) {
            Log.w(TAG, "$label: no meter: $e")
            return
        }
        val measurement = Visualizer.MeasurementPeakRms()
        val powers = mutableListOf<Double>()
        try {
            repeat(seconds) {
                delay(1_000)
                visualizer.getMeasurementPeakRms(measurement)
                val rmsDb = measurement.mRms / 100.0
                // Silence (-96 dB) is left out of the mean, as a loudness meter gates it.
                if (rmsDb > -70) powers += 10.0.pow(rmsDb / 10)
                Log.i(TAG, "$label ${it + 1}s: rms ${"%.1f".format(rmsDb)} dB, peak ${"%.1f".format(measurement.mPeak / 100.0)} dB")
            }
        } finally {
            visualizer.release()
        }
        val mean = if (powers.isEmpty()) Double.NEGATIVE_INFINITY else 10 * log10(powers.average())
        Log.i(TAG, "$label: mean ${"%.1f".format(mean)} dB over ${powers.size} s")
    }

    private companion object {
        const val TAG = "XtraTvLoudness"
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        var job: Job? = null
    }
}
