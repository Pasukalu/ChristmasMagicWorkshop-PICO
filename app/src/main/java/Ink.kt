package studio.northwindow.workshop.content

import kotlin.math.roundToInt

/** Normalized coordinates survive window resizes and the change to print resolution. */
internal data class PenPoint(val x: Float,val y: Float)
internal typealias Ink = List<List<PenPoint>>
internal fun encodeInk(ink: Ink) = ink.joinToString(";") { stroke ->
    stroke.joinToString(" ") { "${(it.x*10000).roundToInt()},${(it.y*10000).roundToInt()}" }
}
internal fun decodeInk(value: String): Ink = if(value.isBlank()) emptyList() else
    value.split(';').take(100).map { line -> line.split(' ').mapNotNull { point ->
        val v=point.split(',')
        val x=v.firstOrNull()?.toIntOrNull() ?: return@mapNotNull null
        val y=v.getOrNull(1)?.toIntOrNull() ?: return@mapNotNull null
        PenPoint((x/10000f).coerceIn(0f,1f),(y/10000f).coerceIn(0f,1f))
    }}.filter { it.isNotEmpty() }

/** v1.4 only saved the mutable ornament. Migrate it once, before opening the editor. */
internal fun sealedInk(posted:Boolean, snapshot:String?, ornament:String?):String? {
    if (!posted) return null
    return snapshot?.takeIf { decodeInk(it).isNotEmpty() }
        ?: ornament?.takeIf { decodeInk(it).isNotEmpty() }
}
