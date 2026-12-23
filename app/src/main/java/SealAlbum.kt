package studio.northwindow.workshop.content

import kotlin.math.roundToInt

/** Six most recent distinct postmarks. Original full resolution drawings stay in their own keys. */
internal class SealAlbum(raw:String?){
    var entries=raw.orEmpty().split('|').take(6).mapNotNull{
        if(it.length>30000)null else decodeInk(it).takeIf{ink->ink.isNotEmpty()}
    }
        private set
    fun record(ink:Ink){
        if(ink.isEmpty())return
        val useful=ink.filter{it.isNotEmpty()}.take(100)
        if(useful.isEmpty())return
        val limit=2100/useful.size
        val mark=useful.map{line->
            if(line.size<=limit)line.toList()
            else List(limit){line[(it*line.lastIndex.toFloat()/(limit-1)).roundToInt()]}
        }
        val key=encodeInk(mark)
        entries=(listOf(mark)+entries.filterNot{encodeInk(it)==key}).take(6)
    }
    fun pack()=entries.joinToString("|"){encodeInk(it)}
}
