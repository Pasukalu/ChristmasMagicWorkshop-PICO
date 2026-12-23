package studio.northwindow.workshop.content

import kotlin.math.*

/**
 * Preserve target IDs even across the -π / π seam. Cut at the widest empty
 * sector and redistribute only crowded bearings. At the minimum radius two
 * adjacent centres are at least .220 apart (hit diagonal .209).
 */
internal fun pocketMap(relative:List<Pair<Float,Float>>):List<Pair<Float,Float>> {
    require(relative.size<=6)
    if(relative.isEmpty()) return emptyList()
    val circle=2f*PI.toFloat()
    val gap=1f
    val n=relative.size
    val angles=relative.map { (x,z)->atan2(x,z).takeIf{it.isFinite()} ?: 0f }
    val order=angles.indices.sortedBy { angles[it] }
    val cut=order.indices.maxBy { i->
        angles[order[(i+1)%n]]+(if(i==n-1)circle else 0f)-angles[order[i]]
    }+1
    val ids=List(n){order[(cut+it)%n]}
    val raw=FloatArray(n){angles[ids[it]]+if(cut+it>=n)circle else 0f}
    // Pool adjacent violations on the angles after subtracting the minimum gap.
    val offset=FloatArray(n)
    val count=IntArray(n)
    var blocks=0
    for(i in 0 until n){
        offset[blocks]=raw[i]-i*gap
        count[blocks++]=1
        while(blocks>1 && offset[blocks-2]>offset[blocks-1]){
            val b=--blocks
            val total=count[b-1]+count[b]
            offset[b-1]=(offset[b-1]*count[b-1]+offset[b]*count[b])/total
            count[b-1]=total
        }
    }
    val mid=(offset.first()+offset[blocks-1])*.5f
    val room=(circle-gap*n)*.5f
    val result=MutableList(n){0f to 0f}
    var i=0
    for(b in 0 until blocks)repeat(count[b]){
        val id=ids[i]
        val a=offset[b].coerceIn(mid-room,mid+room)+gap*i++
        val (x,z)=relative[id]
        val metres=hypot(x,z).takeIf{it.isFinite()} ?: 0f
        val radius=.231f+.036f*(metres/3f).coerceAtMost(1f)
        result[id]=radius*sin(a) to radius*cos(a)
    }
    return result
}

internal fun snowmanHit(from:Vertex,to:Vertex,base:Vertex,scale:Float):Boolean {
    val dx=to.x-from.x;val dy=to.y-from.y;val dz=to.z-from.z
    val x=base.x-from.x;val y=base.y+.31f*scale-from.y;val z=base.z-from.z
    val u=((x*dx+y*dy+z*dz)/max(1e-7f,dx*dx+dy*dy+dz*dz)).coerceIn(0f,1f)
    return hypot(hypot(x-u*dx,z-u*dz),y-u*dy)<.045f+.305f*scale
}

/** Keep the full head/antler envelope on the selected footprint after easing. */
internal fun bellBounds(x:Float,z:Float,compact:Boolean):Pair<Float,Float> =
    if(compact) x.coerceIn(-1.075f,-.89f) to z.coerceIn(-.25f,.422f)
    else x.coerceIn(-1.57f,-.94f) to z.coerceIn(-.54f,.63f)
