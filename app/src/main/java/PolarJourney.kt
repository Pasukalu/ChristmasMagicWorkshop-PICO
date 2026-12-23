package studio.northwindow.workshop.content

import kotlin.math.*

/** Only this state machine can advance chapter two. Transient tracking state isn't a save file. */
internal enum class PolarStep(val clue:String,val keepsake:String="") {
    INVITE("轻点这里，读铃铛的新来信"),
    HAT("星光落在雪人的帽子上，点一点","雪人的礼帽"),
    ROBIN("摊掌接住知更鸟，或轻点它","知更鸟的羽毛"),
    ICE("双手捧暖冰晶，或轻点三次","掌心暖意"),
    TRAIN("点拱门鸣笛，等列车进站","极光车票"),
    BELL("摸摸铃铛的额头，或轻点它","铃铛的星扣"),
    JOIN("双掌合捧再分开，或轻点碎片"),
    HOME("北极星已归位  ·  轻点读回信");
    val count get()=(ordinal-1).coerceIn(0,5)
}
internal class PolarJourney(initial:String?){
    var step=PolarStep.entries.firstOrNull{it.name==initial}?:PolarStep.INVITE
        private set
    var warmth=0f
        private set
    var armed=false
        private set
    private var contact=0f
    private var until=0f
    private var gateTimer=0f
    private val hold=WishHold()
    fun cancelMotion(){
        hold.clear();contact=0f;gateTimer=0f;armed=false
    }
    private fun advance(t:Float):Boolean{
        if(t<until || step==PolarStep.HOME)return false
        step=PolarStep.entries[step.ordinal+1]
        warmth=0f;until=t+.55f;cancelMotion()
        return true
    }
    fun touch(target:PolarStep,t:Float):Boolean{
        if(target!=step || t<until || target==PolarStep.HOME)return false
        when(target){
            PolarStep.TRAIN->{armed=true;return false}
            PolarStep.ICE->{
                warmth=min(1f,warmth+.34f);until=t+.28f
                if(warmth<1f)return false
                until=t
            }
            else->Unit
        }
        return advance(t)
    }
    fun frame(t:Float,dt:Float,palm:Boolean,cup:Boolean,paired:Boolean,release:Boolean,atGate:Boolean):Boolean{
        if(t<until)return false
        when(step){
            PolarStep.ROBIN->{
                contact=if(palm)contact+dt else 0f
                if(contact>.82f)return advance(t)
            }
            PolarStep.ICE->{
                if(cup && paired)warmth=min(1f,warmth+dt*.64f)
                if(warmth>=1f)return advance(t)
            }
            PolarStep.TRAIN->if(armed){
                gateTimer+=dt
                // A lost transform cannot trap players who used the accessible whistle.
                if(atGate || gateTimer>5.2f)return advance(t)
            }
            PolarStep.JOIN->if(hold.sample(cup,paired,release,dt))return advance(t)
            else->Unit
        }
        return false
    }
}

internal fun trainAtGate(degrees:Float):Boolean{
    if(!degrees.isFinite())return false
    val a=degrees*PI.toFloat()/180f
    return abs(atan2(sin(a),cos(a)))<.22f
}

internal const val NORTH_INVITATION="昨晚收到了你的信。可北极星碎成了五片，邮车找不到家了。雪人一直捂着帽子，能帮我看看吗？"
internal const val NORTH_REPLY="我认得这道光，是你寄来的那一笔。现在每一班晚归的列车，都能沿着它找到家。谢谢你，小邮差。"
