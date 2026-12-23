package studio.northwindow.workshop.content

import kotlin.math.*

internal enum class VillageSky(val title:String){
    LOCAL("随时间"), DAWN("晨曦"), FAIR("晴雪"), FLURRY("大雪"), LIGHTS("极光");
    fun resolve(hour:Int)=if(this!=LOCAL)this else when(hour){
        in 5..8->DAWN
        in 9..15->FAIR
        in 16..18->FLURRY
        else->LIGHTS
    }
}

internal data class VillageLife(
    val sky:VillageSky=VillageSky.LOCAL,
    val people:Boolean=true,
    val charms:String="102030201003",
    val visits:Int=0
){
    fun pack()="v1|${sky.name}|${if(people)1 else 0}|$charms|$visits"
    fun hang(index:Int,color:Int):VillageLife{
        if(index !in charms.indices || color !in 0..4 || color==4 && visits==0)return this
        return copy(charms=charms.replaceRange(index,index+1,color.toString()))
    }
    companion object{
        fun read(raw:String?):VillageLife{
            val f=raw?.split('|')?:return VillageLife()
            if(f.size!=5 || f[0]!="v1" || f[2] !in listOf("0","1"))return VillageLife()
            val n=f[4].toIntOrNull()?.takeIf{it in 0..999}?:return VillageLife()
            val sky=VillageSky.entries.find{it.name==f[1]}?:return VillageLife()
            if(f[3].length!=12 || f[3].any{it !in '0'..(if(n>0)'4' else '3')})return VillageLife()
            return VillageLife(sky,f[2]=="1",f[3],n)
        }
    }
}

// A straight patrol corridor must clear the full building footprint and every rail segment.
internal data class Walk(val start:GroundPoint,val end:GroundPoint)
internal fun patrols(plan:VillagePlan):List<Walk>{
    val paths=mutableListOf<Walk>()
    for(row in listOf(.48f,-.43f,.25f,-.2f,0f,.65f,-.65f)){
        if(paths.any{abs(it.start.z-row)<.16f})continue
        var first=0
        var best=0
        var length=0
        for(j in 0..55){
            val p=GroundPoint(-1.35f+.05f*j,row)
            if(j==55 || plan.items.any{it.at.distance(p)<it.radius+.103f} ||
                trackDistance(p,plan.track)<.168f){
                if(j-first>length){length=j-first;best=first}
                first=j+1
            }
        }
        if(length>=6)paths+=Walk(GroundPoint(-1.35f+.05f*best,row),GroundPoint(-1.35f+.05f*(best+length-1),row))
        if(paths.size==3)break
    }
    return paths
}

internal data class CabPose(val pos:GroundPoint,val heading:Float){
    fun local(p:GroundPoint):GroundPoint{
        val dx=p.x-pos.x;val dz=p.z-pos.z
        return GroundPoint(dx*cos(heading)+dz*sin(heading), dz*cos(heading)-dx*sin(heading))
    }
}

// Only the model moves. The headset retains its tracked pose, including head turns and leaning.
internal class CabRide(private val rail:List<GroundPoint>){
    private val ends=FloatArray(rail.size+1)
    init{
        require(rail.size==TRACK_STEPS)
        for(i in rail.indices){
            val length=rail[i].distance(rail[(i+1)%rail.size])
            require(length.isFinite() && length>0f)
            ends[i+1]=ends[i]+length
        }
    }
    val length get()=ends.last()
    var distance=0f
        private set
    var running=false
    var brisk=false
    var laps=0
        private set
    var finaleAt=Float.NEGATIVE_INFINITY
        private set
    fun finishLap(previous:Int,now:Float):Boolean{
        if(previous!=0 || laps!=1 || finaleAt.isFinite())return false
        finaleAt=now
        return true
    }
    private var speed=0f
    private fun point(d:Float):GroundPoint{
        val p=((d%length)+length)%length
        val i=ends.binarySearch(p).let{if(it<0)-it-2 else it}.coerceIn(0,rail.lastIndex)
        return rail[i].mix(rail[(i+1)%rail.size],(p-ends[i])/(ends[i+1]-ends[i]))
    }
    private fun tangent():Float{
        val a=point(distance-.075f);val b=point(distance+.11f)
        return atan2(b.x-a.x,a.z-b.z)
    }
    var pose=CabPose(point(0f),tangent())
        private set
    fun tick(seconds:Float):CabPose{
        if(!running){speed=0f;return pose}
        if(!seconds.isFinite() || seconds<=0)return pose
        val dt=seconds.coerceAtMost(.06f)
        val delta=atan2(sin(tangent()-pose.heading),cos(tangent()-pose.heading))
        val target=(if(brisk).155f else .088f)*(1f-abs(delta)*1.6f).coerceIn(.16f,1f)
        speed+=(target-speed).coerceIn(-.35f*dt,.10f*dt)
        distance+=speed*dt
        if(distance>=length){distance-=length;laps++}
        pose=CabPose(point(distance),pose.heading+delta.coerceIn(-.48f*dt,.48f*dt))
        return pose
    }
}
