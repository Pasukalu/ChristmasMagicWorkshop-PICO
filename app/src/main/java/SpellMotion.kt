package studio.northwindow.workshop.content

import kotlin.math.*

/** Three alternating strokes within a second. A teleport, tremor or single swipe cannot shake. */
internal class ShakeDetector {
    private var previous:Float?=null
    private var extreme=0f
    private var direction=0
    private var legs=0
    private var age=0f
    private var pause=0f
    fun reset(){previous=null;legs=0;age=0f;direction=0}
    fun sample(x:Float?,dt:Float):Boolean{
        pause=(pause-dt).coerceAtLeast(0f)
        if(x==null || !x.isFinite() || dt !in .001f.. .105f || pause>0f){reset();return false}
        age+=dt
        val prev=previous
        previous=x
        if(prev==null || abs(x-prev)>.15f || age>1.12f){
            extreme=x;age=0f;direction=0;legs=0;return false
        }
        val delta=x-extreme
        if(direction*delta>0f)extreme=x
        else if(abs(delta)>.073f){
            direction=if(delta>0)1 else -1
            extreme=x
            if(legs++==0)age=0f
            if(legs>=3){reset();pause=2.3f;return true}
        }
        return false
    }
}

internal enum class Spell(val label:String) {
    SNOW("漫天飞雪"), RING("星光门"), COMET("流星雨"), BLOOM("掌心烟花"), LIGHT("点亮小屋")
}

/** XY projection in the initial viewer frame. Reject open paths, scribbles and wrist jitter. */
internal fun glyph(path:List<Vertex>):Spell? {
    if(path.size<12)return null
    val w=path.maxOf{it.x}-path.minOf{it.x}
    val h=path.maxOf{it.y}-path.minOf{it.y}
    if(min(w,h)<.113f || max(w,h)>.70f || w/h !in .48f..2.08f)return null
    val cx=path.minOf{it.x}+w*.5f
    val cy=path.minOf{it.y}+h*.5f
    if(hypot(path.first().x-path.last().x,path.first().y-path.last().y)>.30f*min(w,h))return null
    var winding=0f
    var total=0f
    var previous=0f
    var radiusError=0f
    var length=0f
    for((i,p) in path.withIndex()){
        val x=(p.x-cx)*2/w;val y=(p.y-cy)*2/h
        val angle=atan2(y,x)
        if(i!=0){
            val d=atan2(sin(angle-previous),cos(angle-previous))
            winding+=d;total+=abs(d)
            length+=hypot((p.x-path[i-1].x)*2/w,(p.y-path[i-1].y)*2/h)
        }
        radiusError+=abs(hypot(x,y)-1f)
        previous=angle
    }
    if(abs(winding)<total*.78f)return null
    return when {
        abs(winding) in 10.4f..14.4f && length in 8f..12f && radiusError/path.size>.17f -> Spell.COMET
        abs(winding) in 5f..7.4f && length in 5f..8f && radiusError/path.size<.24f -> Spell.RING
        else -> null
    }
}

/** Hold the pose after drawing, or lower the index, to finish a continuous stroke. */
internal class AirPen {
    private val points=ArrayList<Vertex>(180)
    private var still=0f
    private var elapsed=0f
    private var wait=0f
    var centre=Vertex(0f,0f,-.65f)
        private set
    fun clear(){points.clear();still=0f;elapsed=0f}
    fun sample(p:Vertex?,dt:Float):Spell? {
        wait=max(0f,wait-dt)
        if(wait>0f)return null
        val last=points.lastOrNull()
        if(last==null && p==null)return null
        elapsed+=dt
        if(p!=null){
            val d=if(last==null)0f else hypot(hypot(p.x-last.x,p.y-last.y),p.z-last.z)
            if(d>.135f || elapsed>4f || points.size>=260)clear()
            if(points.isEmpty() || d>.008f){points+=p;still=0f}else still+=dt
        }else still+=dt
        if(still<.21f)return null
        val result=if(elapsed in .40f..4.1f)glyph(points) else null
        if(result!=null){
            centre=Vertex(points.map{it.x}.average().toFloat(),points.map{it.y}.average().toFloat(),points.last().z)
            wait=1.2f
        }
        clear()
        return result
    }
}

/** Closed hand held briefly, then extended. Lost joints are not a release. */
internal class FistBurst {
    private var closed=0f
    private var window=0f
    private var pause=0f
    fun reset(){closed=0f;window=0f}
    fun sample(length:Float?,dt:Float):Boolean {
        pause=max(0f,pause-dt)
        if(length==null || pause>0f || !length.isFinite()){reset();return false}
        window=max(0f,window-dt)
        if(length<.092f){
            closed+=dt
            if(closed>.32f)window=.38f
        }else{
            closed=0f
            if(window>0f && length>.145f){reset();pause=1.6f;return true}
        }
        return false
    }
}
