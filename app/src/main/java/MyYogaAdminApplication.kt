import android.app.Application
//import android.content.Context
//import android.os.Handler
//import android.os.Looper
//import android.util.Log
//import com.example.myyogaadmin.CloudManager
//import com.google.firebase.FirebaseApp
//import com.google.firebase.database.FirebaseDatabase
//
//class MyYogaAdminApplication : Application() {
//    companion object {
//        private lateinit var appContext: Context
//        fun getAppContext(): Context = appContext
//    }
//
//    override fun onCreate() {
//        super.onCreate()
//        appContext = this
//        try {
//            FirebaseApp.initializeApp(this)
//            FirebaseDatabase.getInstance().setPersistenceEnabled(true)
//            Log.d("MyYogaAdminApplication", "Firebase initialized successfully")
//            Handler(Looper.getMainLooper()).postDelayed({
//                CloudManager.getInstance().testFirebaseConnection()
//            }, 2000)
//        } catch (e: Exception) {
//            Log.e("MyYogaAdminApplication", "Firebase initialization failed: ${e.message}", e)
//        }
//    }
//}