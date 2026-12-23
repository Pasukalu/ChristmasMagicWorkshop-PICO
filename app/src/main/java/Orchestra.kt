package studio.northwindow.workshop.content

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.SystemClock
import android.util.Log
import kotlin.math.*

internal enum class Balance(val label:String,val beat:Float,val tune:Float){
    BOTH("合奏",1f,1f), BEAT("突出节奏",1f,.32f), TUNE("突出旋律",.32f,1f)
}

/** A single output clock keeps the buses aligned through pauses and live gain changes. */
internal class Orchestra(private val ctx:Context,val cue:Cue,val inRoom:Boolean,val story:Boolean){
    @Volatile private var done=false
    @Volatile private var focus=true
    @Volatile var paused=false
    @Volatile var balance=Balance.BOTH
    @Volatile var master=.34f
    @Volatile var ms=0;private set
    @Volatile var error=false;private set
    @Volatile var music:ScoreMap?=null;private set
    @Volatile var finished=false;private set
    val running get()=focus && !done && !paused && !finished && !error && music!=null
    private val worker=Thread(::stream,"WorkshopConcert")
    fun start(){worker.start()}
    fun focus(on:Boolean){focus=on}
    fun stop(){done=true}
    private fun stream(){
        var player:AudioTrack?=null
        try {
            val name=cue.name.lowercase()
            val data=ctx.assets.open("concert/$name.mix").use{ScoreMap.decode(it)}
            if(done)return
            val audio=AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(24000).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
                .setBufferSizeInBytes(max(7680,AudioTrack.getMinBufferSize(24000,AudioFormat.CHANNEL_OUT_STEREO,AudioFormat.ENCODING_PCM_16BIT)))
                .setTransferMode(AudioTrack.MODE_STREAM).build()
            player=audio
            music=data
            val buffer=ConcertBuffer(data)
            val silence=ShortArray(960)
            val write={samples:ShortArray,offset:Int,length:Int->
                audio.write(samples,offset,length,AudioTrack.WRITE_NON_BLOCKING)
            }
            var playing=false
            var lastProgress=0L
            Log.i(TAG,"Concert ready ${cue.title}, ${data.notes.size} notes")
            while(!done){
                if(paused || !focus){
                    if(playing){audio.pause();playing=false}
                    Thread.sleep(24);continue
                }
                if(!playing){
                    // Fill the output queue before starting or resuming a cold device.
                    val mix=balance
                    while(!done && !paused && focus &&
                        buffer.send(mix.beat*master,mix.tune*master,write)){}
                    if(done || paused || !focus)continue
                    audio.play();playing=true
                    lastProgress=SystemClock.elapsedRealtime()
                }
                val head=audio.playbackHeadPosition
                val now=SystemClock.elapsedRealtime()
                if(head/24!=ms)lastProgress=now
                check(now-lastProgress<5000){"Audio playback stalled"}
                ms=min(head,data.frames)/24
                if(buffer.drained){
                    if(head>=data.frames-1){
                        ms=data.duration
                        finished=true
                        Log.i(TAG,"Concert finished $name at $ms ms, underruns=${audio.underrunCount}")
                        break
                    }
                    // Keep the mixer supplied while the last real frames reach the speaker.
                    // Only the score duration contributes to gameplay, never this silence.
                    check(write(silence,0,silence.size)>=0)
                    Thread.sleep(5);continue
                }
                val mix=balance
                if(!buffer.send(mix.beat*master,mix.tune*master,write))Thread.sleep(6)
            }
        }catch(e:Exception){
            if(!done){error=true;Log.w(TAG,"Concert output unavailable",e)}
        }finally{
            runCatching{player?.pause();player?.flush()}
            player?.release()
        }
    }
}
