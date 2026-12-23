package studio.northwindow.workshop.content

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

/** Metres. Only a deliberate paired pinch can take over from single-hand editing. */
internal class Spread {
    var engaged=false
        private set
    var fraction=0f
        private set
    private var initial=0f
    private var start=0f
    private var held=0f
    private var missing=0f

    fun reset(){
        held=0f;missing=0f;engaged=false
    }

    // null means no commit. A brief tracking dropout must never count as a release.
    fun sample(span:Float?, strength:Float, open:Boolean, dt:Float,editing:Boolean=false):Boolean? {
        if(span==null || !span.isFinite() || span !in .045f..1.5f){
            missing+=dt
            if(missing>.14f) reset()
            return null
        }
        missing=0f
        if(!engaged){
            if(strength<.73f){ held=0f;return null }
            if(held==0f)initial=span
            held+=dt
            if(held<.085f)return null
            engaged=true
            start=if(editing).5f else if(open)1f else 0f
            fraction=start
        }
        if(strength<.38f){
            val target=if(abs(fraction-start)>.48f)!open else open
            reset()
            return target
        }
        fraction=(start+(span-initial)/.32f).coerceIn(0f,1f)
        return null
    }
}

private fun dist(a:Vertex,b:Vertex):Float {
    val x=a.x-b.x;val y=a.y-b.y;val z=a.z-b.z
    return sqrt(x*x+y*y+z*z)
}

/** True when fingers are open and palm normal faces upward (within ~56 deg of +Y). */
internal fun palmUp(
    wrist:Vertex,indexTip:Vertex,middleTip:Vertex,littleTip:Vertex,left:Boolean
):Boolean {
    if(abs(middleTip.y-wrist.y)>.098f || dist(middleTip,wrist)<.135f ||
        dist(littleTip,wrist)<.102f)return false
    val ux=middleTip.x-wrist.x;val uy=middleTip.y-wrist.y;val uz=middleTip.z-wrist.z
    val vx=indexTip.x-littleTip.x;val vy=indexTip.y-littleTip.y;val vz=indexTip.z-littleTip.z
    val cx=uy*vz-uz*vy
    val cy=uz*vx-ux*vz
    val cz=ux*vy-uy*vx
    val len=sqrt(cx*cx+cy*cy+cz*cz)
    if(len<1e-4f)return false
    val up=(if(left)cy else -cy)/len
    return up>.55f
}

internal data class SnowGust(val origin:Vertex,val velocity:Vertex,val strength:Float)

/** Detects a deliberate open-hand wave to summon a swirling snow gust. */
internal class WaveTracker {
    private var last:Vertex?=null
    private var energy=0f
    private var cooldown=0f
    private var svx=0f;private var svy=0f;private var svz=0f

    fun reset(){ last=null;energy=0f;cooldown=0f;svx=0f;svy=0f;svz=0f }

    fun sample(pos:Vertex?,open:Boolean,dt:Float):SnowGust? {
        if(cooldown>0f)cooldown=max(0f,cooldown-dt)
        if(pos==null || !open || dt<=.001f || dt>.12f){
            last=pos
            energy=max(0f,energy-dt*2f)
            return null
        }
        val prev=last
        last=pos
        if(prev==null)return null
        val vx=(pos.x-prev.x)/dt
        val vy=(pos.y-prev.y)/dt
        val vz=(pos.z-prev.z)/dt
        val speed=sqrt(vx*vx+vy*vy+vz*vz)
        if(!speed.isFinite() || speed>7.5f){ energy=0f;return null }
        if(speed>1.05f){
            energy+=(speed-.85f)*dt
            svx=svx*.45f+vx*.55f;svy=svy*.45f+vy*.55f;svz=svz*.45f+vz*.55f
        }else{
            energy=max(0f,energy-dt*1.4f)
        }
        if(cooldown<=0f && energy>=.055f){
            cooldown=.65f
            energy=0f
            val strength=((speed-.85f)/1.6f).coerceIn(.35f,1f)
            return SnowGust(pos,Vertex(svx,svy,svz),strength)
        }
        return null
    }
}

/** Returns midpoint when both palms are cupped together (6..22 cm apart) to gather a wish orb. */
internal fun cuppedPalms(left:Vertex?,right:Vertex?):Vertex? {
    if(left==null || right==null)return null
    val d=dist(left,right)
    if(d !in .06f..(.22f))return null
    return Vertex((left.x+right.x)*.5f,(left.y+right.y)*.5f,(left.z+right.z)*.5f)
}

/** Detects a crisp two-hand clap to toggle aurora night atmosphere without UI buttons. */
internal class ClapTracker {
    private var lastDist:Float?=null
    private var wideTimer=0f
    private var cooldown=0f

    fun reset(){ lastDist=null;wideTimer=0f;cooldown=0f }

    fun sample(left:Vertex?,right:Vertex?,active:Boolean,dt:Float):Boolean {
        if(cooldown>0f)cooldown=max(0f,cooldown-dt)
        if(wideTimer>0f)wideTimer=max(0f,wideTimer-dt)
        if(!active || left==null || right==null || dt<=.001f || dt>.12f){
            lastDist=null
            return false
        }
        val d=dist(left,right)
        val prev=lastDist
        lastDist=d
        if(d>.24f)wideTimer=.45f
        if(prev==null)return false
        val closing=(prev-d)/dt
        if(cooldown<=0f && wideTimer>0f && d<.11f && closing>1.05f){
            cooldown=1.1f;wideTimer=0f
            return true
        }
        return false
    }
}
