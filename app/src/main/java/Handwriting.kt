package studio.northwindow.workshop.content


import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

@Composable internal fun LetterPad(ink: Ink, square:Boolean=false, change: (Ink)->Unit) {
    val latest=androidx.compose.runtime.rememberUpdatedState(ink)
    Canvas((if(square)Modifier.size(236.dp) else Modifier.fillMaxWidth().height(135.dp)).background(Color(0xFFFFE9C2)).pointerInput(Unit) {
        awaitEachGesture {
            val down=awaitFirstDown(requireUnconsumed=false)
            down.consume()
            val base=latest.value
            val stroke=mutableListOf<PenPoint>()
            fun add(p: Offset) {
                if (base.size >= 100 || stroke.size>=768) return
                stroke.add(PenPoint((p.x/size.width).coerceIn(0f,1f),(p.y/size.height).coerceIn(0f,1f)))
                change(base+listOf(stroke.toList()))
            }
            add(down.position)
            while(true) {
                val p=awaitPointerEvent().changes.firstOrNull { it.id==down.id } ?: break
                p.consume()
                if (!p.pressed) break
                if(p.position != p.previousPosition) add(p.position)
            }
        }
    }) {
        for(stroke in ink) for(i in stroke.indices) {
            val a=stroke[maxOf(i-1,0)]
            val b=stroke[i]
            val p=Offset(a.x*size.width,a.y*size.height)
            val q=Offset(b.x*size.width,b.y*size.height)
            if(i==0) drawCircle(Color(0xFF792A30),2.dp.toPx(),p)
            else drawLine(Color(0xFF792A30),p,q,4.dp.toPx(),StrokeCap.Round)
        }
    }
}


