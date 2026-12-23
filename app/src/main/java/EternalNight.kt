package studio.northwindow.workshop.content

import kotlin.math.*

internal const val MIDNIGHT_INVITATION="北极星回来了，午夜钟却忘了怎么唱歌。听听松树、炉火和星星的声音，替我把十二声钟响找回来，好吗？"
internal enum class NightWish(val bell:String,val title:String,val mesh:String,val reply:String){
    PEACE("松树","平安","chime_pine","你把第一声钟响挂在了松枝上。今晚雪再大，窗前总有一盏灯亮着。愿你走过的每一段路，都有人等你平安回来。"),
    HOME("炉火","团圆","chime_home","壁炉旁又多了一双小靴子。你听，最后一班车到了，连最怕冷的雪兔也挤进了屋。姜饼还热，给你留了最大的一块。"),
    COURAGE("星星","勇气","chime_star","最亮的那颗星也有过不敢发光的时候。是你先敲响了钟，它才迈出第一步。明天换我陪你，去试试那件一直想做的事。");
    val bit get()=1 shl ordinal
}

internal const val NIGHT_LENGTH=12
internal val nightPhrases=listOf("012","2101","02120")
internal val nightTune=nightPhrases.joinToString("")
internal val nightTempos=listOf(72,96,120)

/** Only durable data lives here. Demonstrations and finale playback never resume unattended. */
internal data class NightBook(
    val progress:Int=0,val wishes:Int=0,val last:NightWish?=null,
    val song:String="",val bpm:Int=96,val invited:Boolean=false
){
    val complete get()=wishes!=0
    fun has(wish:NightWish)=wishes and wish.bit!=0
    fun pack()=listOf("n1",progress,wishes,last?.name?:"-",song,bpm,if(invited)1 else 0).joinToString("|")

    companion object {
        fun key(slot:Int)="midnight.$slot"
        fun read(raw:String?):NightBook{
            if(raw==null || raw.length>100)return NightBook()
            val parts=raw.split('|')
            if(parts.size!=7 || parts[0]!="n1")return NightBook()
            val progress=parts[1].toIntOrNull()?.takeIf{it in 0..NIGHT_LENGTH}?:0
            val mask=parts[2].toIntOrNull()?.takeIf{it in 0..7}?:0
            val won=NightWish.entries.filter{mask and it.bit!=0}
            val last=won.firstOrNull{it.name==parts[3]}?:won.firstOrNull()
            val song=parts[4].takeIf{validSong(it)}?:""
            val tempo=parts[5].toIntOrNull()?.takeIf{it in nightTempos}?:96
            return NightBook(progress,mask,last,song,tempo,parts[6]=="1" || progress>0 || mask!=0)
        }
        fun validSong(song:String)=song.length in 1..NIGHT_LENGTH &&
            song.any{it in '0'..'2'} && song.all{it in '0'..'2' || it=='-'}
    }
}

internal enum class NightPhase { REST, LISTEN, ANSWER, CHOOSE, READY, FINALE }

/** Pure, untimed echo puzzle. Clockwise lights are earned one at a time. */
internal data class NightGame(
    val book:NightBook, val phase:NightPhase=NightPhase.REST,
    val choice:NightWish?=null, val guided:Boolean=false, val wrong:Boolean=false
){
    val verse get()=when(book.progress){in 0..2->0;in 3..6->1;else->2}
    val phrase get()=nightPhrases[verse]
    val cursor get()=book.progress-when(verse){0->0;1->3;else->7}
    val expected get()=if(phase==NightPhase.ANSWER)nightTune[book.progress]-'0' else -1
    val active get()=phase!=NightPhase.REST
    val finale get()=phase==NightPhase.FINALE

    fun begin(restart:Boolean=false):NightGame{
        val next=book.copy(progress=if(restart)0 else book.progress,invited=true)
        return NightGame(next,if(next.progress==NIGHT_LENGTH)NightPhase.CHOOSE else NightPhase.LISTEN)
    }
    fun listen()=if(phase==NightPhase.ANSWER)copy(phase=NightPhase.LISTEN,wrong=false) else this
    fun answer()=if(phase==NightPhase.LISTEN)copy(phase=NightPhase.ANSWER) else this
    fun strike(lane:Int):NightGame {
        if(lane !in 0..2)return this
        if(phase==NightPhase.CHOOSE || phase==NightPhase.READY)
            return copy(choice=NightWish.entries[lane],phase=NightPhase.READY)
        if(phase!=NightPhase.ANSWER)return this
        if(lane!=expected)return copy(wrong=true)
        val next=book.copy(progress=book.progress+1)
        val phase=when{
            next.progress==NIGHT_LENGTH->NightPhase.CHOOSE
            cursor+1==phrase.length->NightPhase.LISTEN
            else->NightPhase.ANSWER
        }
        return copy(book=next,phase=phase,wrong=false)
    }
    fun confirm():NightGame{
        if(phase!=NightPhase.READY || choice==null)return this
        return copy(book=book.copy(wishes=book.wishes or choice.bit,last=choice),phase=NightPhase.FINALE)
    }
    fun replay(wish:NightWish)=if(book.has(wish))NightGame(book,NightPhase.FINALE,wish) else this
    fun stop()=NightGame(book)
}

/** Quantized sequencer. Clock jumps never emit a burst of overdue notes. */
internal class ChimeSequence(val notes:String,bpm:Int,lead:Float=.35f){
    private val interval=60f/bpm
    private var elapsed=-lead
    var index=-1;private set
    val done get()=index>=notes.length
    val lane get()=notes.getOrNull(index)?.digitToIntOrNull()?:-1
    init {
        require(NightBook.validSong(notes) && bpm in nightTempos && lead>=0f)
    }
    fun tick(dt:Float):Boolean{
        if(done || !dt.isFinite() || dt<=0f)return false
        elapsed+=dt
        if(elapsed<0f)return false
        val at=min(notes.length,(elapsed/interval).toInt())
        if(at==index)return false
        index=at
        return true
    }
}

/** Require the finger to leave a bell before a new touch can sound. */
internal class ChimeTouch {
    private var armed=false
    fun clear(){armed=false}
    fun sample(distance:Float,lane:Int):Int{
        if(!distance.isFinite() || lane !in 0..2){clear();return -1}
        if(distance>.109f)armed=true
        if(armed && distance in 0f.. .071f){armed=false;return lane}
        return -1
    }
}

internal const val NIGHT_SECONDS=37.12f

/** Audio is the clock while available. Muting, loading failures and stalled playback
 * must still allow the final letter to arrive. A late callback never rewinds the show. */
internal class NightTimeline{
    var time=0f;private set
    var silent=false;private set
    private var stalled=0f
    val done get()=time>=NIGHT_SECONDS
    fun step(dt:Float,headMs:Int?,finished:Boolean):Float{
        if(done || dt<=0f || !dt.isFinite())return 0f
        val before=time
        if(!silent && finished)time=NIGHT_SECONDS
        else if(!silent && headMs!=null && headMs>=0){
            val position=headMs*.001f
            if(position>time){time=min(position,NIGHT_SECONDS);stalled=0f}
            else{
                stalled+=dt
                if(stalled>=4f)silent=true
            }
        }else silent=true
        if(silent)time=min(NIGHT_SECONDS,time+dt)
        return time-before
    }
}

/** Orbit in the same local metre coordinates as the clock, never through the viewer. */
internal data class LanternPose(val x:Float,val y:Float,val z:Float,val scale:Float,val turn:Float)
internal fun lanternPose(i:Int,elapsed:Float,wish:NightWish):LanternPose{
    val start=1.1f+i*.61f
    val u=((elapsed-start)/(NIGHT_SECONDS-start-.75f)).coerceIn(0f,1f)
    val rise=(u*4f).coerceAtMost(1f)
    val fade=((1f-u)*5f).coerceIn(0f,1f)
    val phase=i*2.39996f+elapsed*(.24f+.025f*wish.ordinal)
    val radius=(.36f+.13f*(i%3))*rise
    val x=sin(phase)*radius
    val y=-.05f+rise*(.14f+.085f*(i%4)+.062f*sin(phase*2f))+u*u*.32f
    val z=-.83f-rise*.63f+cos(phase)*radius*.57f
    return LanternPose(x,y,z,min(rise*3f,1f)*fade*(.62f+.09f*(i%3)),phase*57.29578f)
}
