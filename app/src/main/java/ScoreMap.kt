package studio.northwindow.workshop.content

import java.io.DataInputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

internal data class Note(val at:Int,val lane:Int)
internal class ScoreMap(val frames:Int,val levels:ByteArray,val notes:List<Note>,val pcm:ShortArray){
    fun level(ms:Int,lane:Int):Float {
        if(ms<0 || lane !in 0..1)return 0f
        val i=ms/20*2+lane
        return if(i in levels.indices)(levels[i].toInt() and 255)/255f else 0f
    }
    val duration get()=frames/24
    companion object {
        fun decode(input:InputStream):ScoreMap {
            val source=DataInputStream(input.buffered())
            fun int()=Integer.reverseBytes(source.readInt())
            require(int()==0x33574d43)
            val n=int();val bands=int();val count=int()
            require(n in 24000..4_000_000 && bands==n/480 && count in 1..1000)
            val levels=ByteArray(2*bands).also{source.readFully(it)}
            var previous=-500
            val notes=List(count){
                val note=Note(int(),int())
                require(note.lane in 0..1 && note.at in 0 until n/24 && note.at-previous>=400)
                previous=note.at
                note
            }
            val pcm=ShortArray(n*2)
            // Keep one PCM copy, even when opening the two-minute score.
            val buffer=ByteArray(32768)
            val samples=ByteBuffer.wrap(buffer).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
            var offset=0
            while(offset<pcm.size){
                val length=min(samples.capacity(),pcm.size-offset)
                source.readFully(buffer,0,length*2)
                samples.rewind()
                samples.get(pcm,offset,length)
                offset+=length
            }
            require(source.read()==-1)
            return ScoreMap(n,levels,notes,pcm)
        }
    }
}
internal enum class Timing(val label:String){
    PERFECT("正好"), EARLY("稍早"), LATE("稍晚"), WRONG("换一边"), WAIT("再等等"), MISSED("错过了")
}

/** Correct the input timestamp only. Music, animation and beat envelopes keep the output clock. */
internal const val MAX_OFFSET_MS=160
internal fun judgedMs(outputMs:Int,offset:Int)=
    (outputMs-offset.coerceIn(-MAX_OFFSET_MS,MAX_OFFSET_MS)).coerceAtLeast(0)

/** Award stars for completed performances only. A miss can never be made up by repeated taps. */
internal fun concertStars(hits:Int,total:Int):Int=when{
    total<=0 || hits !in 0..total->0
    hits*100>=total*95->3
    hits*100>=total*75->2
    hits*100>=total*50->1
    else->0
}

internal data class ConcertRecord(val score:Int=0,val stars:Int=0){
    fun improve(run:CatchRun)=ConcertRecord(max(score,run.score),max(stars,run.stars))
    companion object{
        fun key(slot:Int,cue:Cue)="concert.$slot.${cue.name}"
    }
}

internal class CatchRun(private val notes:List<Note>){
    var score=0;private set
    var chain=0;private set
    var hits=0;private set
    var next=0;private set
    var perfect=0;private set
    var longest=0;private set
    var timing:Timing?=null;private set
    var feedbackAt=-1000;private set
    var feedbackLane=-1;private set
    val stars get()=concertStars(hits,notes.size)
    private fun report(ms:Int,lane:Int,value:Timing){
        feedbackAt=ms;feedbackLane=lane;timing=value
    }
    fun advance(ms:Int){
        while(next<notes.size && notes[next].at<ms-200){
            val note=notes[next++]
            report(note.at+200,note.lane,Timing.MISSED)
            chain=0
        }
    }
    fun strike(ms:Int,lane:Int):Boolean {
        advance(ms)
        val note=notes.getOrNull(next)?:return false
        val delta=ms-note.at
        if(delta < -200 || lane!=note.lane){
            report(ms,lane,if(delta < -200)Timing.WAIT else Timing.WRONG)
            return false
        }
        val exact=abs(delta)<=96
        if(exact)perfect++
        report(ms,lane,when{exact->Timing.PERFECT;delta<0->Timing.EARLY;else->Timing.LATE})
        chain++;hits++;next++;longest=max(chain,longest)
        score+=(if(exact)100 else 60)+min(chain,12)*4
        return true
    }
}
internal fun mixBuses(pcm:ShortArray,first:Int,out:ShortArray,frames:Int,rhythm:Float,melody:Float){
    for(i in 0 until frames){
        val j=(first+i)*2
        val bed=pcm[j]*rhythm
        val tune=pcm[j+1]*melody
        out[i*2]=(bed+tune*.81f).toInt().coerceIn(-32768,32767).toShort()
        out[i*2+1]=(bed*.81f+tune).toInt().coerceIn(-32768,32767).toShort()
    }
}

/** A partial or blocked write must not move the beat or accelerate a fader. */
internal class ConcertBuffer(private val chart:ScoreMap){
    private val block=ShortArray(960)
    private var offset=0
    private var length=0
    private var frames=0
    private var beat=0f
    private var tune=0f
    val drained get()=frames==chart.frames && offset==length

    fun send(rhythm:Float,melody:Float,write:(ShortArray,Int,Int)->Int):Boolean{
        if(drained)return false
        if(offset==length){
            val count=min(block.size/2,chart.frames-frames)
            beat+=(rhythm-beat)*.32f
            tune+=(melody-tune)*.32f
            mixBuses(chart.pcm,frames,block,count,beat,tune)
            frames+=count
            offset=0
            length=2*count
        }
        val written=write(block,offset,length-offset)
        check(written in 0..(length-offset) && written%2==0){"Audio output error: $written"}
        offset+=written
        return written>0
    }
}
