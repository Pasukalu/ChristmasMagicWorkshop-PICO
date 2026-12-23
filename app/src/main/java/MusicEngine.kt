package studio.northwindow.workshop.content

import android.content.Context
import android.media.MediaPlayer
import android.util.Log
import kotlin.math.*

/**
 * The audio service may be restarting while the launcher is already responsive.
 * Keep rendering independent of playback. Keep just the new cue and its fading tail.
 */
internal class MusicEngine(private val ctx:Context){
    private class Voice(val cue:Cue){
        var player:MediaPlayer?=null
        var ready=false
        var started=false
        var ended=false
        var gain=0f
        var volume=-1f
        var waiting=0f
        fun dispose(){
            val p=player
            player=null
            if(p!=null)runCatching{
                p.setOnPreparedListener(null);p.setOnErrorListener(null);p.setOnCompletionListener(null)
                p.release()
            }
        }
    }
    private var current:Voice?=null
    private var tail:Voice?=null
    private var wanted:Cue?=null
    private var retry=0f
    private var failures=0
    private var paused=false
    private var closed=false
    private fun failed(v:Voice,why:String){
        if(v!==current && v!==tail)return
        Log.w(TAG,"Music unavailable ${v.cue.file} ($why)")
        if(v===current){
            current=null
            failures++
            retry=if(failures<3)2f else 30f
        }else tail=null
        v.dispose()
    }
    private fun load(cue:Cue){
        val v=Voice(cue)
        current=v
        try{
            val p=MediaPlayer()
            v.player=p
            p.setOnErrorListener{_,what,extra->failed(v,"$what/$extra");true}
            p.setOnPreparedListener{
                if(current===v && !closed)v.ready=true
            }
            ctx.assets.openFd("sound/${cue.file}").use{p.setDataSource(it.fileDescriptor,it.startOffset,it.length)}
            p.isLooping=true;p.setVolume(0f,0f);p.prepareAsync()
        }catch(e:Exception){failed(v,e.toString())}
    }
    private fun mix(v:Voice,gain:Float,volume:Float){
        val player=v.player?:return
        try{
            if(!v.ready || v.ended)return
            if(!v.started){
                player.start();v.started=true;failures=0
                Log.i(TAG,"Music started ${v.cue.file}")
            }
            v.gain=gain.coerceIn(0f,1f)
            val lv=v.gain*volume*v.cue.gain
            if(lv!=v.volume){player.setVolume(lv,lv);v.volume=lv}
        }catch(e:Exception){failed(v,e.toString())}
    }
    fun focus(on:Boolean){
        paused=!on
        if(!on)for(v in listOfNotNull(current,tail)){
            if(v.started && !v.ended)runCatching{v.player?.pause();v.started=false}
        }
    }
    fun tick(cue:Cue?,volume:Float,dt:Float){
        if(closed || paused)return
        if(cue!=wanted){
            wanted=cue;retry=0f;failures=0
            val v=current
            if(v!=null){
                if(v.ready && v.started && !v.ended){
                    tail?.dispose();tail=v
                }else v.dispose()
                current=null
            }
        }
        retry-=dt
        if(cue!=null && current==null && retry<=0f)load(cue)
        val v=current
        if(v!=null){
            if(v.ready)mix(v,v.gain+dt*1.45f,volume)
            else{
                v.waiting+=dt
                if(v.waiting>6f)failed(v,"prepare timeout")
            }
        }
        tail?.let{out->
            val gain=out.gain-dt*(if(cue==null)5f else 1.28f)
            if(gain<=0f){out.dispose();tail=null}else mix(out,gain,volume)
        }
    }
    fun restart(){current?.dispose();current=null;retry=0f}
    fun close(){
        closed=true
        current?.dispose();tail?.dispose();current=null;tail=null
    }
}
