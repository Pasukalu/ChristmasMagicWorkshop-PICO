package studio.northwindow.workshop.content

import kotlin.math.*

internal class IntentGate {
    private var cooldown=0f
    private var lastSpan:Float?=null
    var opening=false;private set
    fun reset(){cooldown=0f;lastSpan=null;opening=false}
    fun cup(a:Vertex?,b:Vertex?,up:Boolean,clap:Boolean,dt:Float):Vertex?{
        opening=false
        cooldown=max(0f,cooldown-dt)
        if(a==null || b==null){lastSpan=null;return null}
        val span=hypot(hypot(a.x-b.x,a.z-b.z),a.y-b.y)
        opening=up && !clap && span>.22f
        if(clap || abs(span-(lastSpan?:span))>dt*.75f)cooldown=.42f
        lastSpan=span
        return if(up && !opening && cooldown<=0f && abs(a.y-b.y)<.095f)cuppedPalms(a,b) else null
    }
}
internal class MailRoute {
    var step=0;private set
    fun reset(){step=0}
    fun ring(index:Int,count:Int):Boolean{
        if(count<=0 || index !in 0 until count)return false
        if(index==step)step++
        return step==count
    }
}
internal fun canWish(mask:Int,posted:Boolean)=mask and 15==15 && posted
internal fun miniaturePoint(x:Float,z:Float,cx:Float,cz:Float):Pair<Float,Float>{
    val a=atan2(x-cx,z-cz)
    return sin(a)*.238f to cos(a)*.238f
}
internal fun safeMat(compact:Boolean)=if(compact).71f to .80f else 1f to 1f

internal class WishHold{
    var amount=0f;private set
    private var grace=0f
    fun clear(){amount=0f;grace=0f}
    fun sample(cupped:Boolean,tracked:Boolean,opened:Boolean,dt:Float):Boolean{
        if(!tracked){clear();return false}
        if(cupped){amount=min(1f,amount+dt*.85f);grace=.22f;return false}
        if(opened && amount>=.40f && grace>0f){clear();return true}
        grace-=dt
        if(grace<=0f)clear()
        return false
    }
}
