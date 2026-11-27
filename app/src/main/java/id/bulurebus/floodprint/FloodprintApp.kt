package id.bulurebus.floodprint

import android.app.Application
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import id.bulurebus.floodprint.data.Notify
import id.bulurebus.floodprint.data.Repo
import org.osmdroid.config.Configuration

class FloodprintApp : Application() {
    override fun onCreate() {
        super.onCreate()
        FirebaseApp.initializeApp(
            this,
            FirebaseOptions.Builder()
                .setApiKey(BuildConfig.FIREBASE_API_KEY)
                .setProjectId(BuildConfig.FIREBASE_PROJECT_ID)
                .setApplicationId(BuildConfig.FIREBASE_APP_ID)
                .build(),
        )
        // Server ubin OpenStreetMap mewajibkan User-Agent yang mengenali aplikasi.
        Configuration.getInstance().userAgentValue = packageName
        Notify.createChannels(this)
        // Selama proses aplikasi hidup, peringatan baru muncul sebagai notifikasi.
        Repo.watchNewAlerts { Notify.show(this, it) }
    }
}
