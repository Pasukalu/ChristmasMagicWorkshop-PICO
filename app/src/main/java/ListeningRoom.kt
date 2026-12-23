package studio.northwindow.workshop.content

import androidx.compose.runtime.*

internal class ListeningRoom(private val s:Studio){
    private val engine=MusicEngine(s.ctx)
    private val key get()="stereo.${s.slot}"
    private fun selection()=Cue.entries.firstOrNull{it.name==s.prefs.getString(key,null)}
    var manual by mutableStateOf(selection())
        private set
    var volume by mutableIntStateOf(s.prefs.getInt("musicLevel",3).coerceIn(1,5))
        private set
    var effects by mutableIntStateOf(s.prefs.getInt("effectLevel",3).coerceIn(0,5))
        private set
    var tapOffset by mutableIntStateOf(s.prefs.getInt("concertOffsetMs",0).coerceIn(-MAX_OFFSET_MS,MAX_OFFSET_MS))
        private set
    fun setOffset(ms:Int){
        tapOffset=ms.coerceIn(-MAX_OFFSET_MS,MAX_OFFSET_MS)
        s.prefs.edit().putInt("concertOffsetMs",tapOffset).apply()
    }
    var muted by mutableStateOf(s.w.music==0)
        private set
    var now by mutableStateOf<Cue?>(null)
        private set
    var began by mutableIntStateOf(0)
        private set
    private var peakUntil=-1f
    fun reset(){
        endConcert()
        muted=s.w.music==0;manual=selection();peakUntil=-1f;now=null
        engine.restart()
    }
    fun celebrate(){peakUntil=s.t+22f}
    fun select(cue:Cue?){
        endConcert()
        if(manual==cue && !muted)engine.restart()
        manual=cue;muted=false;s.w.music=1
        if(!s.preview)s.prefs.edit().putString(key,cue?.name).apply()
        s.refresh()
    }
    fun toggle(){
        endConcert()
        muted=!muted
        s.w.music=if(muted)0 else 1
        s.refresh()
    }
    fun adjust(music:Boolean,delta:Int){
        if(music)volume=(volume+delta).coerceIn(1,5) else effects=(effects+delta).coerceIn(0,5)
        s.prefs.edit().putInt("musicLevel",volume).putInt("effectLevel",effects).apply()
        if(!music)s.play(4)
    }

    var concert by mutableStateOf<Orchestra?>(null)
        private set
    var bassLight=0f;private set
    var tuneLight=0f;private set
    var balance by mutableStateOf(Balance.BOTH)
        private set
    fun mix(value:Balance){
        balance=value
        concert?.balance=value
    }
    fun record(cue:Cue):ConcertRecord{
        val key=ConcertRecord.key(s.slot,cue)
        return ConcertRecord(s.prefs.getInt(key,0),s.prefs.getInt("$key.stars",0).coerceIn(0,3))
    }
    fun saveConcert(show:Orchestra,run:CatchRun){
        if(show!==concert || !show.finished || show.inRoom || s.preview)return
        val cue=show.cue
        val name=ConcertRecord.key(s.slot,cue)
        val old=record(cue)
        val next=old.improve(run)
        if(next!=old)s.prefs.edit().putInt(name,next.score).putInt("$name.stars",next.stars).apply()
    }
    private var focused=true
    fun focus(on:Boolean){
        focused=on
        concert?.focus(on)
        engine.focus(on && concert==null)
    }
    fun perform(cue:Cue,inRoom:Boolean=false,story:Boolean=false){
        if(cue !in Cue.album || muted)return
        concert?.stop()
        engine.focus(false)
        now=null
        concert=Orchestra(s.ctx,cue,inRoom,story).also{
            it.master=volume*.09f
            it.balance=if(story)Balance.BOTH else balance
            it.focus(focused)
            it.start()
        }
    }
    fun endConcert(){
        concert?.stop() ?: return
        concert=null
        bassLight=0f;tuneLight=0f
        engine.focus(focused)
    }
    fun frame(dt:Float){
        val show=concert
        if(show!=null){
            if(show.inRoom && !show.story && (show.finished || (show.error && !Desk.visible)))endConcert()
            else{
                val chart=show.music
                val on=show.running && !s.evening.budget
                val ms=show.ms
                val smoothing=(dt*9f).coerceIn(0f,1f)
                val beat=if(on && chart!=null)chart.level(ms,0)*show.balance.beat else 0f
                val tune=if(on && chart!=null)chart.level(ms,1)*show.balance.tune else 0f
                bassLight+=(beat-bassLight)*smoothing
                tuneLight+=(tune-tuneLight)*smoothing
                return
            }
        }
        val cue=chooseCue(manual,muted,s.t<peakUntil,s.stockingReply!=null,Desk.drawing,
            if(s.village.active)s.village.plan.speed>0 && s.village.plan.track.isNotEmpty()
            else (s.north.hunting && s.north.step==PolarStep.TRAIN) || (s.hasChapter(8) && !s.hasChapter(16)),
            s.evening.resting)
        if(cue!=now){now=cue;began++}
        val level=volume*.09f*when{
            s.night.active->.32f
            s.evening.resting->.72f
            else->1f
        }
        engine.tick(cue,level,dt)
    }
    fun close(){concert?.stop();engine.close()}
}
