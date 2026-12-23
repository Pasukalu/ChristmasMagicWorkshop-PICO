package studio.northwindow.workshop.platform

import android.app.Application
import com.pico.spatial.ui.foundation.dsl.launch
import studio.northwindow.workshop.mainApp

class SpatialApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        launch(::mainApp)
    }
}

