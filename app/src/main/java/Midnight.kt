package studio.northwindow.workshop.content

import androidx.compose.runtime.*
import com.pico.spatial.core.math.Vector3
import kotlin.math.*

/** Binds the third chapter to the current save slot. Both the panel and MR use this controller. */
internal class Midnight(private val s:Studio) {
    private val key get()=NightBook.key(s.slot)
    private fun read()=NightGame(NightBook.read(s.prefs.getString(key,null)))
    var game by mutableStateOf(read())
        private set
    var flash by mutableIntStateOf(-1)
        private set
    private var flashUntil=0f
    private var nextPress=0f
    private var sequence:ChimeSequence?=null
    private var lastPulse=-1
    private var timeline=NightTimeline()
    private var stage:MidnightStage?=null
    private val contact=ChimeTouch()
    private val cup=WishHold()
    private var player:Orchestra?=null
    private var personal:ChimeSequence?=null
    val book get()=game.book
    val active get()=game.active
    val finale get()=game.finale
    val unlocked get()=s.hasChapter(16) && s.north.step==PolarStep.HOME && !s.preview
    val available get()=unlocked && !s.north.finale && !s.evening.resting
    val title get()=if(!active && book.complete)"永恒的圣诞夜  ·  ${Integer.bitCount(book.wishes)} / 3 封信"
        else "永恒的圣诞夜  ·  ${book.progress} / 12"
    val clue get()=when(game.phase){
        NightPhase.REST->when{
            !s.expanded->"轻点展开雪村  ·  午夜钟在等你"
            book.complete && book.progress==12->"钟声已响  ·  轻点重读心愿信"
            book.invited->"轻点继续  ·  找回十二声钟响"
            else->"第三章  ·  轻点读铃铛的来信"
        }
        NightPhase.LISTEN->"第${game.verse+1}段  ·  看亮起的铃，听完再敲"
        NightPhase.ANSWER->when{
            game.wrong || game.guided->"下一音「${NightWish.entries[game.expected].bell}」· 点这里代敲"
            else->"敲第 ${game.cursor+1}/${game.phrase.length} 音  ·  点钟重听，点此代敲"
        }
        NightPhase.CHOOSE->"选一枚铃  ·  左平安  中团圆  右勇气"
        NightPhase.READY->"「${game.choice!!.title}」· 捧手再分开，或点钟许愿"
        NightPhase.FINALE->"午夜灯会  ·  点钟收信"
    }

    private fun apply(next:NightGame){
        if(s.preview)return
        if(book!=next.book)s.prefs.edit().putString(key,next.book.pack()).apply()
        game=next
    }
    fun saveSong(song:String,bpm:Int){
        if(!s.preview && NightBook.validSong(song) && bpm in nightTempos){
            apply(game.copy(book=book.copy(song=song,bpm=bpm)))
        }
    }
    fun reload(){
        pause()
        game=read()
        nextPress=0f
    }
    private fun prepare():Boolean{
        if(!available || s.floor.scanning || s.waitPermission || s.guideStep<4)return false
        s.village.leave()
        s.music.endConcert()
        s.end(false);s.closeStockingReply();s.spells.writing=false;s.spells.cancelInput()
        s.setClean(false)
        if(!s.expanded)s.act(10)
        if(!s.expanded)return false
        contact.clear();cup.clear()
        stage=stage?:MidnightStage(s)
        stage?.reset()
        nextPress=s.t+.25f
        return true
    }
    fun begin(panel:Boolean=false,restart:Boolean=false):Boolean{
        if(active || !prepare())return false
        val invite=!book.invited && !panel
        apply(game.begin(restart))
        if(game.phase==NightPhase.LISTEN)demonstrate()
        if(invite)s.readStory(MIDNIGHT_INVITATION)
        return true
    }
    fun pause(){
        if(!active)return
        if(player!=null && player===s.music.concert)s.music.endConcert()
        player=null;sequence=null;personal=null;flash=-1
        contact.clear();cup.clear()
        stage?.hide()
        game=game.stop()
        s.suppress=s.t+.26f
    }
    fun hint(){
        if(game.phase==NightPhase.ANSWER)game=game.copy(guided=!game.guided)
    }
    fun assist(){
        when(game.phase){
            NightPhase.REST->when{
                !s.expanded->s.act(10)
                book.complete && book.progress==NIGHT_LENGTH->readLetter(book.last!!)
                else->begin()
            }
            NightPhase.ANSWER->strike(game.expected)
            NightPhase.LISTEN->Unit
            NightPhase.CHOOSE->Desk.open(s,false)
            NightPhase.READY->confirm()
            NightPhase.FINALE->finish()
        }
    }
    fun readLetter(wish:NightWish){
        if(!book.has(wish) || s.preview)return
        pause()
        s.readStory(wish.reply)
    }
    fun replay(wish:NightWish):Boolean{
        if(active || !book.has(wish) || !prepare())return false
        apply(game.replay(wish))
        launch()
        return true
    }
    fun demonstrate(){
        if(game.phase!=NightPhase.ANSWER && game.phase!=NightPhase.LISTEN)return
        game=game.listen()
        sequence=ChimeSequence(game.phrase,if(game.guided)72 else 96,.52f)
        flash=-1;contact.clear()
    }
    private fun ring(lane:Int){
        flash=lane;flashUntil=s.t+.36f
        stage?.ring(lane,s.t)
    }
    fun strike(lane:Int){
        if(!available || s.t<nextPress || s.stockingReply!=null || lane !in 0..2)return
        if(game.phase!=NightPhase.ANSWER && game.phase!=NightPhase.CHOOSE && game.phase!=NightPhase.READY)return
        nextPress=s.t+.23f
        ring(lane)
        apply(game.strike(lane))
        cup.clear()
        if(game.phase==NightPhase.LISTEN)demonstrate()
        if(game.phase==NightPhase.CHOOSE)s.play(8)
    }
    fun confirm():Boolean{
        if(!available || game.phase!=NightPhase.READY || s.t<nextPress)return false
        apply(game.confirm())
        launch()
        return true
    }
    private fun launch(){
        timeline=NightTimeline();lastPulse=-1
        flash=-1;contact.clear();cup.clear()
        nextPress=s.t+1.2f
        s.music.perform(Cue.STAR,inRoom=true,story=true)
        player=s.music.concert
        val motif=book.song.ifEmpty{nightTune}
        personal=ChimeSequence(motif,book.bpm,1.2f)
        s.play(8)
    }
    private fun finish(){
        val wish=game.choice?:return
        if(!finale || s.t<nextPress)return
        pause()
        s.play(4)
        s.readStory(wish.reply)
    }
    fun handle(id:Int):Boolean{
        if(!active)return false
        if(id==18 && !finale)return false
        if(id==10 && !finale){pause();return false}
        if(s.stockingReply!=null)return false
        if(stage?.visible!=true || s.t<nextPress)return true
        when(id){
            in 170..172->strike(id-170)
            173->when(game.phase){
                NightPhase.ANSWER->demonstrate()
                NightPhase.READY->confirm()
                NightPhase.FINALE->finish()
                else->Unit
            }
            99->assist()
        }
        return true
    }
    private fun ending(dt:Float,star:Vector3){
        val music=player?.takeIf{it===s.music.concert && !it.error}
        val delta=timeline.step(dt,music?.ms,music?.finished==true)
        if(timeline.silent && player!=null){
            if(player===s.music.concert)s.music.endConcert()
            player=null
        }
        if(timeline.done){finish();return}
        personal?.let{melody->
            if(melody.tick(delta) && melody.lane>=0)ring(melody.lane)
        }
        val pulse=(timeline.time/3f).toInt()
        if(lastPulse!=pulse){
            lastPulse=pulse
            if(!s.evening.budget && pulse in 1..11 && pulse%3==1){
                val p=Vector3(star.x+(if(pulse%2==0)-.26f else .26f),star.y+.06f,star.z)
                s.spells.cast(if(game.choice==NightWish.COURAGE)Spell.COMET else Spell.BLOOM,p,false)
            }
        }
    }
    fun frame(dt:Float,canPlay:Boolean,tip:Vector3?,cupped:Boolean,star:Vector3){
        val view=stage?:return
        if(!active){view.hide();return}
        if(!available || !s.expanded || s.cleanMode){pause();return}
        val panel=Desk.visible && Desk.journey
        if(!canPlay || (Desk.visible && !panel)){
            view.hide();contact.clear();cup.clear()
            return
        }
        if(s.t>=flashUntil)flash=-1
        val demo=sequence
        if(game.phase==NightPhase.LISTEN && demo!=null && demo.tick(dt)){
            if(demo.done){
                game=game.answer();sequence=null;nextPress=s.t+.08f;contact.clear()
            }else ring(demo.lane)
        }
        if(finale)ending(dt,star)
        if(!active)return
        if(!panel && !finale && game.phase!=NightPhase.LISTEN){
            val lane=view.touch(contact,tip)
            if(lane>=0)strike(lane)
            if(game.phase==NightPhase.READY && cup.sample(cupped,s.paired,s.releasing,dt))confirm()
        }else{contact.clear();cup.clear()}
        if(panel)view.hide() else view.render(game,s.t,dt,timeline.time)
    }
}
