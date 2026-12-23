package studio.northwindow.workshop.content

import androidx.compose.runtime.*
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.math.Vector3
import kotlin.math.*

/** All particles live in Stage-local metres. Their pool is shared across spells. */
internal class RoomMagic(private val s:Studio){
    var writing by mutableStateOf(false)
    var collection by mutableIntStateOf(s.prefs.getInt("spells.${s.slot}",0))
        private set
    var houseLit by mutableStateOf(s.prefs.getBoolean("cottage.${s.slot}",false))
        private set
    private val shake=ShakeDetector()
    private val pen=AirPen()
    private val pool=s.group()
    private val trail=List(28){s.art.model("glitter",pool).also{it.enabled=false}}
    private val trailAge=FloatArray(trail.size){-30f}
    private var next=0
    private var lastTip:Vector3?=null
    private var lastDraw=0f
    private val particles=List(64){i->
        s.art.model(if(i%8==0)"northstar" else "glitter",pool).also{it.enabled=false}
    }
    private val portalTrain=s.art.model("engine",pool).also{it.enabled=false}
    private val halo=s.art.model("spark",pool,"halo",BlendingMode.ADD).also{it.enabled=false}
    private val windows=ArrayList<Entity>()
    private var origin=Vector3.ZERO
    private var began=-50f
    private var snowAt=-50f
    private var spell=Spell.RING
    val snowPower get()=(1f-(s.t-snowAt)/12f).coerceIn(0f,1f)
    fun registerCottage(parent:Entity,scale:Float){
        val g=s.group(parent).size(scale)
        s.art.model("house0",g)
        windows+=s.art.model("spark",g,"halo",BlendingMode.ADD).move(0f,.085f,.087f)
        s.hit(s.group(g).move(0f,.117f,0f),107,.221f,.225f,.16f)
    }
    fun reload(){
        writing=false;began=-50f;snowAt=-50f
        trailAge.fill(-30f);cancelInput()
        collection=s.prefs.getInt("spells.${s.slot}",0)
        houseLit=s.prefs.getBoolean("cottage.${s.slot}",false)
    }
    fun cancelInput(){pen.clear();shake.reset();lastTip=null}
    fun cast(which:Spell,point:Vector3=Vector3(.04f,.03f,-1.05f),record:Boolean=true){
        if(!s.preview && record){
            val mask=collection or (1 shl which.ordinal)
            if(mask!=collection){
                collection=mask;s.prefs.edit().putInt("spells.${s.slot}",mask).apply()
            }
        }
        if(which==Spell.SNOW){
            snowAt=s.t;s.magic=s.t;s.evening.setWeather(true)
            s.playSpatial(5,point)
            return
        }
        if(which==Spell.LIGHT){
            houseLit=!houseLit
            if(!s.preview)s.prefs.edit().putBoolean("cottage.${s.slot}",houseLit).apply()
            s.playSpatial(if(houseLit)8 else 4,point);return
        }
        origin=s.nearHead(point,.48f)
        began=s.t;spell=which
        s.playSpatial(if(which==Spell.BLOOM)1 else 2,origin)
    }
    fun sample(dt:Float,palm:Vector3?,tip:Vector3?,burst:Vector3?){
        if(shake.sample(palm?.x,dt))cast(Spell.SNOW,palm!!)
        if(!writing){pen.clear();return}
        if(burst!=null){cast(Spell.BLOOM,burst);pen.clear();return}
        val result=pen.sample(tip?.let{Vertex(it.x,it.y,it.z)},dt)
        if(result!=null){
            val c=pen.centre
            cast(result,Vector3(c.x,c.y,c.z))
        }
        if(tip==null){lastTip=null;return}
        val p=s.nearHead(tip,.27f)
        val old=lastTip
        if(old==null || s.t-lastDraw>.034f && hypot(hypot(p.x-old.x,p.y-old.y),p.z-old.z)>.008f){
            trail[next].move(p.x,p.y,p.z)
            trailAge[next]=s.t;next=(next+1)%trail.size
            lastTip=p;lastDraw=s.t
        }
    }
    fun frame(t:Float){
        windows.forEach { w->
            w.enabled=houseLit || s.evening.resting
            if(w.selfEnabled)w.size(1.62f+.14f*sin(t*3f))
        }
        trail.forEachIndexed { i,e->
            val f=1f-(t-trailAge[i])/.98f
            if(e.selfEnabled!=(f>0))e.enabled=f>0
            if(f>0)e.size(.14f+f*.49f).rotate(roll=t*94+i*18f)
        }
        val age=t-began
        val gate=spell==Spell.RING && age in 0f..3.3f
        portalTrain.enabled=gate && age in .46f..2.94f
        halo.enabled=gate
        if(gate){
            val p=origin
            halo.move(p.x,p.y,p.z).size(2.9f*sin(PI.toFloat()*age/3.3f))
            val u=((age-.46f)/2.48f).coerceIn(0f,1f)
            val v=u*2f*PI.toFloat()
            portalTrain.move(p.x+.29f*sin(v),p.y+.12f*sin(v*2),p.z-.18f*(1f-cos(v)))
                .size(.47f*sin(PI.toFloat()*u).coerceAtLeast(.01f))
                .rotate(yaw=v*57.29578f,roll=17f*cos(2*v))
        }
        if(age>3.31f && !particles[0].selfEnabled && !particles.last().selfEnabled && !wasActive)return
        wasActive=age<=3.31f
        particles.forEachIndexed { i,e->
            val a=i*2.39996f
            var on=false
            val size=if(i%8==0).105f else .63f
            val p=origin
            when(spell){
                Spell.RING->if(gate){
                    on=true
                    val phase=a+t*1.45f
                    val pulse=(age*3).coerceAtMost(1f)*((3.3f-age)*2).coerceIn(0f,1f)
                    val r=(.178f+.016f*sin(5*phase+age*4))*pulse
                    e.move(p.x+r*cos(phase),p.y+r*sin(phase),p.z+.025f*sin(3*phase))
                        .size(size*pulse).rotate(roll=phase*57.2958f)
                }
                Spell.COMET->{
                    val lane=i/8
                    val u=(age-lane*.22f-(i%8)*.034f)/1.4f
                    if(u in 0f..1f){
                        on=true
                        e.move(1.64f-3.4f*u+.32f*sin(lane*2f),1.02f-u*1.25f+.22f*cos(lane*4f),
                            -1.5f-.34f*cos(lane*3f)-u*.55f)
                            .size(size*(2f-(i%8)*.19f)*sin(PI.toFloat()*u)).rotate(roll=u*190)
                    }
                }
                Spell.BLOOM->{
                    val u=(age-(i%5)*.054f)/1.8f
                    if(u in 0f..1f){
                        on=true
                        val r=(1f-exp(-3f*u))*(.20f+.056f*(i%6))
                        e.move(p.x+r*cos(a),p.y+.52f*u-.85f*u*u+r*sin(a),p.z-u*.32f+.13f*sin(i*4f)*u)
                            .size(size*(1-u)*1.55f).rotate(roll=t*120+i*45f)
                    }
                }
                else->Unit
            }
            if(e.selfEnabled!=on)e.enabled=on
        }
    }
    private var wasActive=false
}
