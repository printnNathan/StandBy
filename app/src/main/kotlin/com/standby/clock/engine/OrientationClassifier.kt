package com.standby.clock.engine

import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.view.Surface
import android.view.WindowManager
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class OrientationClassification(
    val isLandscape: Boolean,
    val isClearlyPortrait: Boolean,
    val isProppedUp: Boolean,
    val tiltAngleDegrees: Int,
    val preferredLandscapeOrientation: Int
)

/**
 * Pure, centralized orientation & stand-tilt classifier shared by StandByMonitorService,
 * StandBySensorMonitor, and unit tests.
 *
 * Fixes BUG-02 (phone lying flat on a table with small x/y noise must never classify as landscape)
 * and COMP-01 (accounts for naturally-landscape tablets).
 */
object OrientationClassifier {

    private const val MIN_LATERAL_GRAVITY_ENTER = 5.0f // ~30° tilt off flat
    private const val MIN_LATERAL_GRAVITY_STAY = 4.2f
    private const val MIN_PORTRAIT_GRAVITY = 5.0f

    fun classify(
        x: Float,
        y: Float,
        z: Float,
        wasLandscape: Boolean = false,
        isNaturallyLandscapeDevice: Boolean = false
    ): OrientationClassification {
        // On naturally-landscape tablets, natural X/Y axes are swapped relative to phones
        val effX = if (isNaturallyLandscapeDevice) y else x
        val effY = if (isNaturallyLandscapeDevice) x else y

        val magnitude = sqrt(effX * effX + effY * effY + z * z).coerceAtLeast(0.01f)
        val cosFromFlat = (abs(z) / magnitude).coerceIn(0f, 1f)
        // acos(|z|/g): 0° when lying flat on a table (|z| ≈ g), 90° when upright in a stand (z ≈ 0)
        val uprightAngle = Math.toDegrees(acos(cosFromFlat.toDouble()))
            .roundToInt()
            .coerceIn(0, 90)

        val isProppedUp = uprightAngle >= 25

        val absX = abs(effX)
        val absY = abs(effY)

        // Require a real lateral gravity component so a flat phone on a table never triggers
        val isLandscape = if (wasLandscape) {
            absX >= MIN_LATERAL_GRAVITY_STAY && absX > absY * 0.95f
        } else {
            absX >= MIN_LATERAL_GRAVITY_ENTER && absX > absY * 1.25f
        }

        val isClearlyPortrait = absY >= MIN_PORTRAIT_GRAVITY && absY > absX * 1.15f

        val preferredOrientation = if (effX >= 0f) {
            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
        }

        return OrientationClassification(
            isLandscape = isLandscape,
            isClearlyPortrait = isClearlyPortrait,
            isProppedUp = isProppedUp,
            tiltAngleDegrees = uprightAngle,
            preferredLandscapeOrientation = preferredOrientation
        )
    }

    fun isNaturallyLandscapeDevice(context: Context): Boolean {
        return runCatching {
            val config = context.resources.configuration
            @Suppress("DEPRECATION")
            val rotation = (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)
                ?.defaultDisplay
                ?.rotation
                ?: Surface.ROTATION_0
            val isLandscapeNow = config.orientation == Configuration.ORIENTATION_LANDSCAPE
            val isNaturalRotation = rotation == Surface.ROTATION_0 || rotation == Surface.ROTATION_180
            (isNaturalRotation && isLandscapeNow) || (!isNaturalRotation && !isLandscapeNow)
        }.getOrDefault(false)
    }
}
