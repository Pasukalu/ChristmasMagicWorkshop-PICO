package studio.northwindow.workshop.content

import kotlin.math.*

/** A rising S bend with constant distance between the centres of the coaches. */
internal class SkyRail(from:Vertex,to:Vertex,sceneScale:Float) {
    val scale=(sceneScale*.8f+.115f).coerceIn(.27f,.63f)
    private val width=(.52f*-to.z).coerceIn(.46f,1.08f)
    private val height=(.40f*width).coerceAtMost(.32f)
    private val samples=Array(201){i->
        val t=i/200f
        val k=t*t*(3-2*t)
        val wave=sin(PI.toFloat()*t)
        Vertex(from.x+(to.x-from.x)*k-width*sin(2*PI.toFloat()*t),
            from.y+(to.y-from.y)*t+wave*(height+.06f*cos(3f*t*PI.toFloat())),
            min(-.67f,from.z+(to.z-from.z)*k-(.41f+.72f*width)*wave*wave))
    }
    private val arc=FloatArray(samples.size)
    val length get()=arc.last()
    init{
        for(i in 1 until samples.size){
            val a=samples[i-1];val b=samples[i]
            arc[i]=arc[i-1]+hypot(hypot(a.x-b.x,a.y-b.y),a.z-b.z)
        }
    }
    fun at(metres:Float):Vertex{
        if(metres<=0)return samples.first()
        if(metres>=length)return samples.last()
        val i=arc.binarySearch(metres)
        if(i>=0)return samples[i]
        val j=-i-1
        val a=samples[j-1];val b=samples[j]
        val t=(metres-arc[j-1])/(arc[j]-arc[j-1])
        return Vertex(a.x+(b.x-a.x)*t,a.y+(b.y-a.y)*t,a.z+(b.z-a.z)*t)
    }
    data class Pose(val p:Vertex,val yaw:Float,val roll:Float,val size:Float)
    fun pose(progress:Float,car:Int):Pose?{
        val spacing=scale*.435f
        val d=(length+3*spacing)*progress-car*spacing
        if(d<=0 || d>=length)return null
        val p=at(d)
        val a=at(d-spacing*.35f);val b=at(d+spacing*.35f)
        val dx=b.x-a.x;val dz=b.z-a.z
        val size=scale*(min(d,length-d)/spacing).coerceIn(.01f,1f)
        return Pose(p,atan2(dz,-dx)*57.2958f,-atan2(b.y-a.y,hypot(dx,dz))*57.2958f,size)
    }
}
