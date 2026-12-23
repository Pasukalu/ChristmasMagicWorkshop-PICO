package studio.northwindow.workshop.content

import kotlin.math.*

internal data class Site(val x:Float,val z:Float,val scale:Float,val compact:Boolean=false)
/** Physical support alone isn't sufficient. In automatic mode keep the lower
 * half of the tree, picking surface, and train in a comfortable viewing cone. */
internal fun Site.inView(eyeAbove:Float):Boolean{
    val range=-z
    if(!eyeAbove.isFinite() || range<.55f)return false
    val rim=range-scale*.78f
    val drop=eyeAbove-.16f*scale
    return drop in -.14f..(.69f*rim) && abs(x)+1.35f*scale<range*.91f &&
        2.35f*scale-eyeAbove<.67f*range
}
internal data class Vertex(val x:Float,val y:Float,val z:Float)
internal data class MapStats(val floorCells:Int,val blockedCells:Int,val freeArea:Float)
internal data class WallSpot(val x:Float,val y:Float,val z:Float,val yaw:Float,val nx:Float,val nz:Float,val isWindow:Boolean)
internal data class EdgeSpot(val x:Float,val y:Float,val z:Float,val yaw:Float)
internal data class RoomDecor(val ceiling:Float,val walls:List<WallSpot>,val furniture:List<EdgeSpot>)
internal data class PropFit(
    val hearth:Boolean=true,
    val gifts:List<Pair<Float,Float>?> = DEFAULT_GIFTS
)
internal val DEFAULT_GIFTS:List<Pair<Float,Float>?> = listOf(
    -.79f to .73f, .80f to .74f, -1.86f to .40f, 1.54f to .56f, -1.76f to -.40f
)

/** Computes a flush wall mount spot using the true triangle/plane surface normal oriented toward (0,0). */
internal fun computeWallSpot(
    verts:List<Vertex>,indices:List<Int>,fallbackNormalXZ:Pair<Float,Float>?,
    ceilH:Float,isWindow:Boolean
):WallSpot? {
    if(verts.isEmpty() || !ceilH.isFinite() || ceilH<1.81f || verts.any{!it.x.isFinite() || !it.y.isFinite() || !it.z.isFinite()})return null
    val cx=verts.map{it.x}.average().toFloat()
    val cy=verts.map{it.y}.average().toFloat()
    val cz=verts.map{it.z}.average().toFloat()
    val dist=hypot(cx,cz)
    if(dist<.55f || dist>4.5f)return null
    var accX=0f;var accZ=0f
    if(indices.size>=3){
        for(i in 0 until indices.size-2 step 3){
            val a=verts.getOrNull(indices[i])?:return null;val b=verts.getOrNull(indices[i+1])?:return null;val c=verts.getOrNull(indices[i+2])?:return null
            val ux=b.x-a.x;val uy=b.y-a.y;val uz=b.z-a.z
            val vx=c.x-a.x;val vy=c.y-a.y;val vz=c.z-a.z
            accX+=uy*vz-uz*vy
            accZ+=ux*vy-uy*vx
        }
    }
    if(hypot(accX,accZ)<1e-4f && fallbackNormalXZ!=null){
        accX=fallbackNormalXZ.first;accZ=fallbackNormalXZ.second
    }
    if(hypot(accX,accZ)<1e-4f){
        accX=-cx;accZ=-cz
    }
    val nLen=hypot(accX,accZ)
    var nx=accX/nLen;var nz=accZ/nLen
    // Orient normal inward toward the room origin (0,0)
    if(nx*(-cx)+nz*(-cz)<0f){ nx=-nx;nz=-nz }
    val yaw=atan2(nx,nz)*180f/PI.toFloat()
    val wy=cy.coerceIn(1.38f,ceilH-.42f)
    // Sample a mounting disc against the union of projected wall triangles.
    fun supported(x:Float,y:Float):Boolean{
        fun side(a:Vertex,b:Vertex):Float{
            val u=a.x*nz-a.z*nx
            return ((b.x*nz-b.z*nx)-u)*(y-a.y)-(b.y-a.y)*(x-u)
        }
        for(i in 0 until indices.size-2 step 3){
            val a=verts.getOrNull(indices[i])?:continue
            val b=verts.getOrNull(indices[i+1])?:continue
            val c=verts.getOrNull(indices[i+2])?:continue
            val p=side(a,b);val q=side(b,c);val r=side(c,a)
            if(abs(p+q+r)>.00001f && (minOf(p,q,r)>=-.00001f || maxOf(p,q,r)<=.00001f))return true
        }
        return false
    }
    for(i in 0..16){
        val a=i*PI.toFloat()/8
        val radius=if(i==16)0f else .33f
        if(!supported(cx*nz-cz*nx+radius*cos(a),wy+radius*sin(a)))return null
    }
    return WallSpot(cx+nx*.038f,wy,cz+nz*.038f,yaw,nx,nz,isWindow)
}

/** Local XZ grid. Only floor triangles count as support. Obstruction always wins. */
internal class SnowMap {
    private val n=140
    private val step=.08f
    private val ground=BooleanArray(n*n)
    private val blocked=BooleanArray(n*n)
    private fun index(x:Float)=floor(x/step).toInt()+n/2
    fun obstacle(x0:Float,z0:Float,x1:Float,z1:Float) {
        val a=max(0,index(x0-.12f));val b=min(n-1,index(x1+.12f))
        for(j in max(0,index(z0-.12f))..min(n-1,index(z1+.12f)))
            for(i in a..b)blocked[j*n+i]=true
    }
    fun triangle(a:Vertex,b:Vertex,c:Vertex,walkable:Boolean){
        val x0=minOf(a.x,b.x,c.x);val x1=maxOf(a.x,b.x,c.x)
        val z0=minOf(a.z,b.z,c.z);val z1=maxOf(a.z,b.z,c.z)
        if(!walkable){obstacle(x0,z0,x1,z1);return}
        fun cross(p:Vertex,q:Vertex,x:Float,z:Float)=(q.x-p.x)*(z-p.z)-(q.z-p.z)*(x-p.x)
        if(abs(cross(a,b,c.x,c.z))<.000001f)return
        for(j in max(0,index(z0))..min(n-1,index(z1)))for(i in max(0,index(x0))..min(n-1,index(x1))){
            val x=(i-n/2+.5f)*step;val z=(j-n/2+.5f)*step
            val u=cross(a,b,x,z);val v=cross(b,c,x,z);val w=cross(c,a,x,z)
            if(minOf(u,v,w)>=-.000001f || maxOf(u,v,w)<=.000001f)ground[j*n+i]=true
        }
    }
    fun supportsLamp(x:Float,z:Float):Boolean {
        for(i in index(x-.17f)..index(x+.17f))for(j in index(z-.17f)..index(z+.17f)){
            if(i !in 0 until n || j !in 0 until n || !ground[j*n+i] || blocked[j*n+i])return false
        }
        return true
    }
    fun stats():MapStats {
        var f=0;var b=0;var free=0
        for(i in ground.indices){
            if(ground[i])f++
            if(blocked[i])b++
            if(ground[i] && !blocked[i])free++
        }
        return MapStats(f,b,free*step*step)
    }
    fun choose(preferred:Float,limit:Float=1f):Site? =
        chooseRange(preferred,limit,3,10,.1f,.08f,14,49,.8f,2.3f,2.95f,2.18f,1.16f,1.21f)

    /** Compact room fallback: only requires core tree + deer + bunny footprint; outer props filtered by fitProps(). */
    fun chooseCompact(preferred:Float,limit:Float=1f):Site? =
        chooseRange(preferred,limit,3,8,.1f,.06f,12,44,.72f,1.9f,2.5f,1.58f,.94f,.98f)?.copy(compact=true)

    /** Tabletop placement: miniature scale (12%..40%) and closer ergonomic desk distance (0.45m..1.8m). */
    fun chooseTable(preferred:Float,limit:Float=.40f):Site? =
        chooseRange(preferred,min(limit,.40f),3,10,.04f,.04f,6,24,.34f,1.0f,1.35f,1.58f,.94f,.98f)?.copy(compact=true)

    /** Checks each furniture/gift spot against the real 8cm obstacle grid so no prop ever clips into walls or furniture. */
    fun fitProps(site:Site,compact:Boolean=false):PropFit {
        fun spotFree(lx:Float,lz:Float,radius:Float):Boolean {
            val wx=site.x+lx*site.scale
            val wz=site.z+lz*site.scale
            val r=radius*site.scale+.06f
            val a=index(wx-r);val b=index(wx+r)
            val c=index(wz-r);val d=index(wz+r)
            if(a<0||b>=n||c<0||d>=n)return false
            for(j in c..d)for(i in a..b){
                val k=j*n+i
                if(!ground[k] || blocked[k])return false
            }
            return true
        }
        val hearthOk=!compact && !site.compact && site.scale>=.26f && spotFree(1.72f,-.32f,.46f)
        val gifts=DEFAULT_GIFTS.map { base->
            val (bx,bz)=if(compact || site.compact) when(base){
                DEFAULT_GIFTS[2]->-1.18f to -.53f
                DEFAULT_GIFTS[3]->.32f to .69f
                DEFAULT_GIFTS[4]->-.32f to .69f
                else->base!!
            } else base!!
            when {
                spotFree(bx,bz,.22f) -> bx to bz
                else -> null
            }
        }
        return PropFit(hearthOk,gifts)
    }

    private fun chooseRange(
        preferred:Float,limit:Float,minK:Int,maxK:Int,scaleStep:Float,pad:Float,
        minJ:Int,maxJ:Int,minFront:Float,minRatio:Float,idealRatio:Float,
        halfW:Float,backD:Float,frontD:Float
    ):Site?{
        val sum=IntArray((n+1)*(n+1))
        val row=n+1
        for(j in 0 until n)for(i in 0 until n){
            val k=(j+1)*row+i+1
            sum[k]=sum[k-1]+sum[k-row]-sum[k-row-1]+if(ground[j*n+i]&&!blocked[j*n+i])0 else 1
        }
        fun free(x:Float,z:Float,r:Float):Boolean{
            val a=index(x-halfW*r-pad);val b=index(x+halfW*r+pad)+1
            val c=index(z-backD*r-pad);val d=index(z+frontD*r+pad)+1
            if(a<0||b>n||c<0||d>n)return false
            return sum[d*row+b]-sum[c*row+b]-sum[d*row+a]+sum[c*row+a]==0
        }
        var best:Site?=null
        var score=Float.NEGATIVE_INFINITY
        for(k in maxK downTo minK){
            val size=min(k*scaleStep,limit)
            if(size<minK*scaleStep-.005f)continue
            for(i in -30..30)for(j in minJ..maxJ){
                val x=i*step;val z=-j*step
                if(abs(x)>-z*.78f || -z<max(minFront+size*frontD,minRatio*size) || !free(x,z,size))continue
                // Reject sites behind furniture, including the far side of a bed, across a 32 cm sight corridor.
                val obstructed=(3 until j).any { s->
                    val rowIdx=(n/2-s)*n
                    val cx=x*s/j
                    val w=.16f*s/j
                    val i0=index(cx).coerceIn(0,n-1)
                    val i1=index(cx-w).coerceIn(0,n-1)
                    val i2=index(cx+w).coerceIn(0,n-1)
                    blocked[rowIdx+i0] || blocked[rowIdx+i1] || blocked[rowIdx+i2]
                }
                if(obstructed)continue
                val value=3.6f*size-abs(z+max(minFront+.55f,size*idealRatio))*.34f-abs(x-preferred)*.38f-abs(x)*.14f
                if(value>score){score=value;best=Site(x,z,size)}
            }
        }
        return best
    }
}
