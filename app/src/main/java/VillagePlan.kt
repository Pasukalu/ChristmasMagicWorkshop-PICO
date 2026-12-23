package studio.northwindow.workshop.content

import kotlin.math.*

/** Coordinates are on the village's snow surface. -Z is the far edge. */
internal data class GroundPoint(val x:Float,val z:Float){
    fun distance(b:GroundPoint)=hypot(x-b.x,z-b.z)
    fun mix(b:GroundPoint,t:Float)=GroundPoint(x+(b.x-x)*t,z+(b.z-z)*t)
    fun bounded(r:Float)=GroundPoint(x.coerceIn(-1.46f+r,1.46f-r),z.coerceIn(-.80f+r,.80f-r))
    fun finite()=x.isFinite() && z.isFinite()
    fun snap()=GroundPoint((x*40).roundToInt()/40f,(z*40).roundToInt()/40f)
}
internal enum class Supply(val title:String,val mesh:String,val scale:Float,val radius:Float,val height:Float,val color:Long){
    HOUSE("雪屋","house0",1.65f,.224f,.36f,0xffbb5044),
    PINE("松树","spruce",.86f,.267f,.67f,0xff24665b),
    LAMP("提灯","lantern",.8f,.109f,.26f,0xffd28728),
    BOX("礼盒","decgift",.88f,.14f,.21f,0xffc43e64),
    FRIEND("雪人","snowman",.70f,.17f,.44f,0xff418dc5),
    RABBIT("雪兔","bunny",.69f,.16f,.37f,0xff995635),
    BRANCH("拐杖糖","candycane",1.3f,.16f,.36f,0xffb63135),
    STATION("车站","station",1f,.25f,.43f,0xff7952a2),
    FIR("圣诞树","festivepine",1f,.255f,.82f,0xff0e7458),
    FIRE("壁炉","fireplace",.37f,.25f,.78f,0xff954634),
    CLOCK("钟楼","clockbase",1.20f,.233f,.54f,0xff27688b)
}
internal data class Building(val kind:Supply,val at:GroundPoint,val turns:Int=0,val step:Int=2){
    val factor get()=.64f+step*.18f
    val radius get()=kind.radius*factor
    val valid get()=at.finite() && turns in 0..15 && step in 0..5 && at==at.bounded(radius)
    fun moved(p:GroundPoint)=copy(at=p.snap().bounded(radius))
}

internal const val TRACK_STEPS=64
internal const val MAX_BUILDINGS=18

private fun resample(points:List<GroundPoint>,count:Int):List<GroundPoint>{
    if(points.size<3)return emptyList()
    val ends=FloatArray(points.size+1)
    for(i in points.indices)ends[i+1]=ends[i]+points[i].distance(points[(i+1)%points.size])
    val length=ends.last()
    if(length !in 1.05f..11.5f)return emptyList()
    var i=0
    return List(count){j->
        val d=length*j/count
        while(i<points.lastIndex && ends[i+1]<=d)i++
        points[i].mix(points[(i+1)%points.size],(d-ends[i])/max(.00001f,ends[i+1]-ends[i]))
    }
}

/** Closed, smoothed loop at near-constant arc length. Short taps never delete a railway. */
internal fun railLoop(path:List<GroundPoint>):List<GroundPoint>{
    if(path.size !in 4..1024 || path.any{!it.finite()})return emptyList()
    val p=path.map{it.bounded(.164f)}
    if(p.maxOf{it.x}-p.minOf{it.x}<.35f || p.maxOf{it.z}-p.minOf{it.z}<.26f)return emptyList()
    var loop=resample(p,32)
    if(loop.isEmpty())return emptyList()
    repeat(2){
        loop=loop.flatMapIndexed{i,a->
            val b=loop[(i+1)%loop.size]
            listOf(a.mix(b,.25f),a.mix(b,.75f))
        }
    }
    return resample(loop,TRACK_STEPS)
}
internal fun loopTemplate(bends:Boolean=false)=railLoop(List(80){
    val a=it*2*PI.toFloat()/80
    GroundPoint(1.21f*cos(a),.61f*sin(a)*(if(bends)cos(a)*1.86f else 1f))
})

internal fun trackDistance(p:GroundPoint,route:List<GroundPoint>):Float{
    var nearest=Float.MAX_VALUE
    for(i in route.indices){
        val a=route[i];val b=route[(i+1)%route.size]
        val x=b.x-a.x;val z=b.z-a.z
        val u=(((p.x-a.x)*x+(p.z-a.z)*z)/max(.000001f,x*x+z*z)).coerceIn(0f,1f)
        nearest=min(nearest,hypot(p.x-a.x-u*x,p.z-a.z-u*z))
    }
    return nearest
}

internal data class VillagePlan(
    val items:List<Building> = emptyList(),val track:List<GroundPoint> = emptyList(),val speed:Int=1
){
    fun fits(b:Building,skip:Int=-1):Boolean{
        if(!b.valid || trackDistance(b.at,track)<b.radius+.102f)return false
        return items.indices.none{it!=skip && items[it].at.distance(b.at)<items[it].radius+b.radius+.012f}
    }
    fun valid():Boolean{
        if(speed !in 0..3 || items.size>MAX_BUILDINGS)return false
        if(track.isNotEmpty() && (track.size!=TRACK_STEPS || track.any{ !it.finite() || abs(it.x)>1.30f || abs(it.z)>.64f }))return false
        if(track.isNotEmpty() && track.indices.any { track[it].distance(track[(it+1)%track.size]) !in .001f.. .19f })return false
        return items.indices.all{fits(items[it],it)}
    }
    fun withItem(b:Building,skip:Int=-1):VillagePlan?{
        if(skip !in -1..items.lastIndex || (skip<0 && items.size>=MAX_BUILDINGS) || !fits(b,skip))return null
        return copy(items=items.toMutableList().apply { if(skip<0)add(b)else set(skip,b) })
    }
    fun place(kind:Supply,at:GroundPoint):VillagePlan?{
        if(!at.finite())return null
        val piece=Building(kind,at)
        for(i in 0..120){
            val a=i*2.39996f;val d=sqrt(i.toFloat())*.042f
            val p=GroundPoint(at.x+d*cos(a),at.z+d*sin(a))
            withItem(piece.moved(p))?.let{return it}
        }
        return null
    }
    fun encode():String=listOf("v1",speed.toString(),
        items.joinToString(";"){"${it.kind.name},${it.at.x},${it.at.z},${it.turns},${it.step}"},
        track.joinToString(";"){"${it.x},${it.z}"}
    ).joinToString("|")
    companion object {
        fun read(raw:String?):VillagePlan?=runCatching{
            require(raw!=null && raw.length<=8192)
            val fields=raw.split("|")
            require(fields.size==4 && fields[0]=="v1")
            val items=fields[2].split(";").filter{it.isNotEmpty()}.map{
                val v=it.split(",");require(v.size==5)
                Building(Supply.valueOf(v[0]),GroundPoint(v[1].toFloat(),v[2].toFloat()),v[3].toInt(),v[4].toInt())
            }
            val track=fields[3].split(";").filter{it.isNotEmpty()}.map{
                val v=it.split(",");require(v.size==2)
                GroundPoint(v[0].toFloat(),v[1].toFloat())
            }
            VillagePlan(items,track,fields[1].toInt()).also { require(it.valid()) }
        }.getOrNull()
        fun example()=VillagePlan(listOf(
            Building(Supply.FIR,GroundPoint(-.1f,-.08f)),
            Building(Supply.STATION,GroundPoint(.48f,0f),15,1),
            Building(Supply.HOUSE,GroundPoint(-.66f,.02f),1,1),
            Building(Supply.LAMP,GroundPoint(.195f,.238f),0,1),
            Building(Supply.BOX,GroundPoint(-.37f,.22f),1,1)
        ),loopTemplate())
    }
}

internal class EditHistory {
    private val past=ArrayDeque<VillagePlan>()
    private val future=ArrayDeque<VillagePlan>()
    fun record(plan:VillagePlan){
        if(past.size==32)past.removeFirst()
        past.addLast(plan);future.clear()
    }
    fun undo(current:VillagePlan):VillagePlan?=past.removeLastOrNull()?.also{future.addLast(current)}
    fun redo(current:VillagePlan):VillagePlan?=future.removeLastOrNull()?.also{past.addLast(current)}
    fun clear(){past.clear();future.clear()}
}
