package studio.northwindow.workshop

import studio.northwindow.workshop.content.HomeStage
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.foundation.dsl.*
import androidx.compose.ui.unit.dp

import com.pico.spatial.ui.foundation.dsl.SpatialAppScope

fun mainApp(scope: SpatialAppScope) =
    with(scope) {
        WindowContainer(id="keepsake",form=Form.Planar,
            defaultSize=WindowContainerSize(width=700.dp,height=620.dp),placement={ Placement.none() }){
            PicoTheme { studio.northwindow.workshop.content.Desk.Panel() }
        }
        WindowContainer(id="guide",form=Form.Planar,
            defaultSize=WindowContainerSize(width=560.dp,height=245.dp),placement={ Placement.none() }){
            PicoTheme { studio.northwindow.workshop.content.Guide.Panel() }
        }
        DefaultStage {
            PicoTheme {
                HomeStage()
            }
        }
    }




