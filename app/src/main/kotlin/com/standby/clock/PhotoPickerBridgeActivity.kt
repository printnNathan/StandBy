package com.standby.clock

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import com.standby.clock.data.StandByMode
import com.standby.clock.engine.StandBySessionTracker
import com.standby.clock.ui.StandByViewModel

/**
 * SEC-10 fix: non-exported internal bridge Activity for launching the Android Photo Picker
 * from StandByActivity after unlocking the keyguard, so exported MainActivity never accepts
 * external photo-picker / return-to-StandBy extras from third-party apps.
 */
class PhotoPickerBridgeActivity : ComponentActivity() {

    private val viewModel: StandByViewModel by viewModels()
    private var returnToStandBy = false
    private var pickerLaunched = false

    private val photoPickerLauncher = registerForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 20)
    ) { uris -> handlePickedUris(uris) }

    private val fallbackDocumentPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> handlePickedUris(uris) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        returnToStandBy = intent?.getBooleanExtra(EXTRA_RETURN_TO_STANDBY, false) == true
        pickerLaunched = savedInstanceState?.getBoolean(KEY_PICKER_LAUNCHED, false) == true

        if (!pickerLaunched) {
            pickerLaunched = true
            runCatching {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }.onFailure {
                runCatching {
                    fallbackDocumentPickerLauncher.launch(arrayOf("image/*"))
                }.onFailure {
                    finish()
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_PICKER_LAUNCHED, pickerLaunched)
    }

    override fun onResume() {
        super.onResume()
        StandBySessionTracker.isMainAppForeground = true
    }

    override fun onPause() {
        StandBySessionTracker.isMainAppForeground = false
        super.onPause()
    }

    private fun handlePickedUris(uris: List<Uri>) {
        if (uris.isNotEmpty()) {
            viewModel.savePickedPhotos(uris) {
                if (returnToStandBy) {
                    viewModel.setDefaultMode(StandByMode.PHOTOS)
                    startActivity(
                        Intent(this, StandByActivity::class.java).apply {
                            putExtra(StandByActivity.EXTRA_AUTO_LAUNCHED, false)
                        }
                    )
                }
                finish()
            }
        } else {
            finish()
        }
    }

    companion object {
        const val EXTRA_RETURN_TO_STANDBY = "extra_return_to_standby"
        private const val KEY_PICKER_LAUNCHED = "key_picker_launched"
    }
}
