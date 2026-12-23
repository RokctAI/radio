package app.radio.fm

import android.content.Intent
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel
import com.ryanheise.audioservice.AudioServiceActivity

class MainActivity : AudioServiceActivity() {

    // Replaces the discontinued back_button_behavior plugin, which was three
    // lines of real behaviour wrapped in an abandoned dependency. Sending the
    // task to the back keeps the process -- and playback -- alive, which is
    // what the player's "Background" exit does.
    //
    // The channel name is radio_sdk's app-neutral contract (see the SDK's
    // src/common/services/app_background.dart) - every composed radio app
    // registers this same channel, whatever its applicationId.
    private val channelName = "rokct.radio/app_background"

    // The update notification tapped while the app is open comes in here.
    // Kept as the activity's intent, where UpdateWatchBridge looks for it.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(UpdateWatchBridge.EXTRA_OPEN_UPDATE, false)) setIntent(intent)
    }

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        val messenger = flutterEngine.dartExecutor.binaryMessenger

        // base_sdk's and comms_sdk's native parts, as base_sdk's MainActivity
        // registers them. The composer puts them next to this file, because
        // the release build keeps only this folder (kotlin_package in
        // .rokct/config/own_files.json; agent queue items 310 and 311).
        // Physical RAM lookup for base_sdk's MemoryPressureService.
        DeviceMemoryBridge.register(messenger, applicationContext)
        // Installs a downloaded update APK (base_sdk NewVersionSheet).
        ApkInstallBridge.register(messenger, this)
        // Looks about twice a day for a new version while the app is closed
        // and says so in a notification (base_sdk NewVersionWatch).
        UpdateWatchBridge.register(messenger, this)
        // Notifications show the app's own logo (comms_sdk).
        NotifyLook.register(messenger, this)

        MethodChannel(messenger, channelName)
            .setMethodCallHandler { call, result ->
                when (call.method) {
                    "minimize" -> {
                        moveTaskToBack(true)
                        result.success(null)
                    }
                    // The original plugin fell through to result.success(1)
                    // after notImplemented(), replying twice and throwing on
                    // newer engines. Return here instead.
                    else -> result.notImplemented()
                }
            }
    }
}
