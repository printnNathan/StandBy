package com.standby.clock.repro

import android.app.Application
import android.app.KeyguardManager
import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.ExifInterface
import android.net.Uri
import android.os.Looper
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.standby.clock.MainActivity
import com.standby.clock.PhotoPickerBridgeActivity
import com.standby.clock.StandByActivity
import com.standby.clock.data.ClockStyle
import com.standby.clock.data.StandByMode
import com.standby.clock.data.StandByPreferences
import com.standby.clock.data.StandByPreferencesRepository
import com.standby.clock.data.WidgetType
import com.standby.clock.engine.LiveAlertItem
import com.standby.clock.engine.PhotoExifProcessor
import com.standby.clock.engine.StandByMediaAndAlertsHub
import com.standby.clock.engine.StandByNotificationListenerService
import com.standby.clock.engine.StandBySessionTracker
import com.standby.clock.repro.ReproSupport.idle
import com.standby.clock.ui.StandByViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowChoreographer
import java.io.File
import java.time.Duration

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "w800dp-h360dp-land")
class SecurityAndV11AuditTest {

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        StandBySessionTracker.isStandByVisible = false
        StandBySessionTracker.isMainAppForeground = false
        StandBySessionTracker.resetDismissLatch()
        StandByMediaAndAlertsHub.dismissCurrentAlert()
    }

    @Test
    fun sec01_personalPhotosProtectedWhenDeviceLockedAndSecureByDefault() {
        val km = app.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        shadowOf(km).setKeyguardLocked(true)
        shadowOf(km).setIsDeviceSecure(true)

        val defaultPrefs = StandByPreferences(photoUris = listOf("file:///private/photo1.jpg"))
        val protectedByDefault = km.isKeyguardLocked && km.isDeviceSecure && !defaultPrefs.showPhotosWhenLocked
        assertTrue("Personal photos must be protected when device is locked & secure by default", protectedByDefault)

        val optInPrefs = defaultPrefs.copy(showPhotosWhenLocked = true)
        val protectedWhenOptedIn = km.isKeyguardLocked && km.isDeviceSecure && !optInPrefs.showPhotosWhenLocked
        assertFalse("Personal photos should be shown when user explicitly opted in", protectedWhenOptedIn)
    }

    @Test
    fun sec08_resolveDisplayAlertRedactsPrivateAndSuppressesSecretWhenLocked() {
        val secretAlert = LiveAlertItem(
            id = "s1",
            appName = "Banco",
            title = "Código 2FA",
            message = "Seu código é 482910",
            visibility = Notification.VISIBILITY_SECRET
        )
        assertNull(
            "VISIBILITY_SECRET alert must never be shown while locked",
            StandByMediaAndAlertsHub.resolveDisplayAlert(
                alert = secretAlert,
                isDeviceLocked = true,
                hideAlertContentWhenLocked = false
            )
        )

        val privateAlert = LiveAlertItem(
            id = "p1",
            appName = "WhatsApp",
            title = "Maria",
            message = "Senha do cofre: 1234",
            visibility = Notification.VISIBILITY_PRIVATE,
            publicTitle = "Nova mensagem",
            publicMessage = "1 conversa"
        )
        val redacted = StandByMediaAndAlertsHub.resolveDisplayAlert(
            alert = privateAlert,
            isDeviceLocked = true,
            hideAlertContentWhenLocked = true
        )
        assertNotNull(redacted)
        assertTrue(redacted!!.isRedacted)
        assertFalse(redacted.title.contains("Maria"))
        assertFalse(redacted.message.contains("1234"))

        val publicVersionShown = StandByMediaAndAlertsHub.resolveDisplayAlert(
            alert = privateAlert,
            isDeviceLocked = true,
            hideAlertContentWhenLocked = false
        )
        assertNotNull(publicVersionShown)
        assertEquals("Nova mensagem", publicVersionShown!!.title)
        assertEquals("1 conversa", publicVersionShown.message)

        val unlocked = StandByMediaAndAlertsHub.resolveDisplayAlert(
            alert = privateAlert,
            isDeviceLocked = false,
            hideAlertContentWhenLocked = true
        )
        assertEquals("Maria", unlocked!!.title)
        assertEquals("Senha do cofre: 1234", unlocked.message)
    }

    @Test
    fun sec08_alertClearedOnListenerDisconnectAndOnStandByPause() {
        StandByMediaAndAlertsHub.setListenerConnected(true)
        StandByMediaAndAlertsHub.postLiveAlert(
            LiveAlertItem(id = "a1", appName = "SMS", title = "Banco", message = "Token 999")
        )
        assertNotNull(StandByMediaAndAlertsHub.latestAlert.value)

        // Listener disconnect clears cached alert
        StandByMediaAndAlertsHub.setListenerConnected(false)
        assertNull(StandByMediaAndAlertsHub.latestAlert.value)

        // StandByActivity.onPause clears cached alert so it cannot leak into Dream or next session
        StandByMediaAndAlertsHub.postLiveAlert(
            LiveAlertItem(id = "a2", appName = "SMS", title = "Banco", message = "Token 888")
        )
        val controller = Robolectric.buildActivity(StandByActivity::class.java).setup()
        controller.pause()
        idle()
        assertNull(
            "StandByActivity.onPause must clear _latestAlert",
            StandByMediaAndAlertsHub.latestAlert.value
        )
    }

    @Test
    fun sec10_photoPickerBridgeIsNotExportedAndMainActivityIgnoresExternalPickerExtras() {
        val bridgeInfo = app.packageManager.getActivityInfo(
            ComponentName(app, PhotoPickerBridgeActivity::class.java),
            0
        )
        assertFalse("PhotoPickerBridgeActivity must be non-exported (SEC-10)", bridgeInfo.exported)

        val spoofedIntent = Intent(app, MainActivity::class.java).apply {
            putExtra("extra_open_photo_picker", true)
            putExtra("extra_return_to_standby", true)
        }
        Robolectric.buildActivity(MainActivity::class.java, spoofedIntent).setup()
        idle()
        assertNull(
            "MainActivity must not launch photo picker or StandBy from external Intent extras",
            shadowOf(app).nextStartedActivity
        )
    }

    @Test
    fun sec11_weatherWidgetActiveCheckMatchesSmartStackPresence() {
        val withoutWeather = StandByPreferences(
            leftWidgetOrder = listOf(WidgetType.ANALOG_CLOCK, WidgetType.BATTERY),
            rightWidgetOrder = listOf(WidgetType.CALENDAR, WidgetType.FOCUS_TIMER)
        )
        assertFalse(StandByViewModel.isWeatherWidgetActive(withoutWeather))

        val withWeatherLeft = withoutWeather.copy(leftWidgetOrder = listOf(WidgetType.WEATHER))
        assertTrue(StandByViewModel.isWeatherWidgetActive(withWeatherLeft))
    }

    @Test
    fun bug10_exifProcessorRotatesPortraitPhotosUpright() {
        val landscape = Bitmap.createBitmap(4, 2, Bitmap.Config.ARGB_8888)

        val rot90 = PhotoExifProcessor.applyExifOrientation(landscape, ExifInterface.ORIENTATION_ROTATE_90)
        assertEquals(2, rot90.width)
        assertEquals(4, rot90.height)

        val rot270 = PhotoExifProcessor.applyExifOrientation(landscape, ExifInterface.ORIENTATION_ROTATE_270)
        assertEquals(2, rot270.width)
        assertEquals(4, rot270.height)

        val normal = PhotoExifProcessor.applyExifOrientation(landscape, ExifInterface.ORIENTATION_NORMAL)
        assertEquals(4, normal.width)
        assertEquals(2, normal.height)
    }

    @Test
    fun bug11_removePhotoDeletesIndividualLocalCopyAndUpdatesPreferences() {
        val photosDir = File(app.filesDir, "standby_photos").apply { mkdirs() }
        val photo1 = File(photosDir, "photo_keep.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val photo2 = File(photosDir, "photo_drop.jpg").apply { writeBytes(byteArrayOf(4, 5, 6)) }
        val uri1 = Uri.fromFile(photo1).toString()
        val uri2 = Uri.fromFile(photo2).toString()

        val repo = StandByPreferencesRepository(app)
        runBlocking { repo.setPhotoUris(listOf(uri1, uri2)) }

        val vm = StandByViewModel(app)
        runBlocking { vm.removePhoto(uri2).join() }
        shadowOf(Looper.getMainLooper()).idle()

        val remaining = runBlocking { repo.preferencesFlow.first().photoUris }
        assertEquals(listOf(uri1), remaining)
        assertTrue("Kept photo must remain on disk", photo1.exists())
        assertFalse("Removed photo file must be deleted from standby_photos/", photo2.exists())
    }

    @Test
    fun bug12_notificationAccessCheckDoesNotMatchPrefixSiblingPackage() {
        Settings.Secure.putString(
            app.contentResolver,
            "enabled_notification_listeners",
            "com.standby.clock.evil/com.standby.clock.evil.FakeListener"
        )
        assertFalse(
            "Prefix-matching sibling package must NOT pass isNotificationAccessEnabled (BUG-12)",
            StandByNotificationListenerService.isNotificationAccessEnabled(app)
        )

        Settings.Secure.putString(
            app.contentResolver,
            "enabled_notification_listeners",
            "${app.packageName}/${StandByNotificationListenerService::class.java.name}"
        )
        assertTrue(
            "Actual package listener should be detected as enabled",
            StandByNotificationListenerService.isNotificationAccessEnabled(app)
        )
    }

    @Test
    fun clockStyleAndMode_persistAcrossViewModelRecreations() {
        val vm1 = StandByViewModel(app)
        runBlocking {
            vm1.setDefaultMode(StandByMode.CLOCKS).join()
            vm1.setClockStyle(ClockStyle.PIXEL_MATRIX).join()
        }
        shadowOf(Looper.getMainLooper()).idle()

        val freshRepo = StandByPreferencesRepository(app)
        val restored = runBlocking { freshRepo.preferencesFlow.first() }
        assertEquals(StandByMode.CLOCKS, restored.defaultMode)
        assertEquals(ClockStyle.PIXEL_MATRIX, restored.clockStyle)
    }
}
