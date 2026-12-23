package studio.northwindow.workshop.content

import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.math.Vector3
import kotlin.math.*

/** Allocated only on the first performance, then reused across rounds and save slots. */
internal class MidnightStage(private val s:Studio){
    private val art=s.art
    private val root=s.group().also{it.enabled=false}
    private val dial=art.model("winterclock",root).move(0f,.086f,-.94f)
    private val hand=art.model("minutearm",dial).move(0f,0f,.038f)
    private val halo=art.model("spark",dial,"halo",BlendingMode.ADD).move(0f,0f,-.029f)
    private val pips=List(12){i->
        val a=(i+1)*PI.toFloat()/6
        art.model("glitter",dial).move(.095f*sin(a),.095f*cos(a),.034f)
    }
    private val points=List(3){i->Vector3((i-1)*.185f,-.09f,-.765f-.027f*abs(i-1))}
    private val stands=points.mapIndexed{i,p->
        s.group(root).move(p.x,p.y,p.z).also{s.hit(it,170+i,.126f,.142f,.106f)}
    }
    private val bells=stands.mapIndexed{i,g->art.model(NightWish.entries[i].mesh,g)}
    private val glows=stands.map{g->art.model("spark",g,"halo",BlendingMode.ADD).move(0f,0f,-.048f)}
    private val markers=stands.map{g->art.model("glitter",g).move(0f,.085f,0f)}
    private val lanterns=List(12){i->
        art.model("wishlantern",root).also{lamp->
            if(i%2==0)art.model("spark",lamp,"halo",BlendingMode.ADD).move(0f,0f,-.032f).size(1.44f)
        }
    }
    private val motes=List(30){art.model("glitter",root)}
    private val hitAt=FloatArray(3){-10f}
    private var angle=0f
    val visible get()=root.selfEnabled
    init{s.hit(s.group(dial),173,.23f,.23f,.09f)}
    fun reset(){hitAt.fill(-10f);angle=0f;hide()}
    fun hide(){if(root.selfEnabled)root.enabled=false}
    fun ring(lane:Int,t:Float){
        hitAt[lane]=t
        s.playSpatial(9+lane,points[lane],0f)
    }
    fun touch(touch:ChimeTouch,tip:Vector3?):Int{
        if(tip==null || !visible){touch.clear();return -1}
        var distance=Float.MAX_VALUE
        var lane=-1
        for(i in 0..2){
            val p=points[i]
            val d=hypot(hypot(p.x-tip.x,p.y-tip.y),p.z-tip.z)
            if(d<distance){distance=d;lane=i}
        }
        return touch.sample(distance,lane)
    }
    fun render(game:NightGame,t:Float,dt:Float,elapsed:Float){
        if(!visible)root.enabled=true
        val finale=game.finale
        val lite=s.evening.budget
        val u=if(finale)min(elapsed/5f,1f) else 0f
        val lift=u*u*(3f-2f*u)
        val count=game.book.progress
        val selected=game.choice?.ordinal?:-1
        val beat=s.music.bassLight
        val tune=s.music.tuneLight
        dial.move(-.38f*lift,.086f+.054f*lift,-.94f-.28f*lift).size(1f-.28f*lift)
        val target=if(finale)360f else count*30f
        angle+=(target-angle)*min(1f,dt*9f)
        hand.rotate(roll=-angle)
        halo.size(1.67f+.10f*sin(t*1.6f)+1.05f*lift+beat)
        for(i in pips.indices){
            val e=pips[i]
            val on=i<count || finale
            if(e.selfEnabled!=on)e.enabled=on
            if(on)e.size(.32f+.11f*sin(3f*t-i)+.12f*tune).rotate(roll=i*30f)
        }
        for(i in 0..2){
            val p=points[i]
            val age=t-hitAt[i]
            val hit=(1f-age/.55f).coerceIn(0f,1f)
            val guide=game.expected==i && (game.guided || game.wrong)
            val highlight=guide || i==selected || hit>.38f
            val swell=if(highlight).17f+.045f*sin(t*6f) else 0f
            val a=elapsed*.82f+2.0944f*i
            stands[i].move(p.x+(i-1)*.102f*lift,p.y+lift*(.033f+.05f*sin(a)),p.z-lift*.13f)
            bells[i].size(1f+hit*.17f+swell*.5f)
                .move(0f,.012f*hit+.003f*sin(t*1.8f+i),0f)
                .rotate(yaw=(1-i)*9f,roll=(1-i)*5f+sin(age*20f)*hit*19f+lift*8f*sin(a)*(.6f+beat))
            glows[i].size(.55f+hit*.92f+swell*3.9f+lift*tune*.55f)
            if(markers[i].selfEnabled!=highlight)markers[i].enabled=highlight
            if(highlight)markers[i].move(0f,.094f+.006f*sin(t*5f),0f).size(.67f).rotate(roll=t*65f)
        }
        for(i in lanterns.indices){
            val lamp=lanterns[i]
            val show=finale && (!lite || i%3==0)
            val p=if(show)lanternPose(i,elapsed,game.choice!!) else null
            val on=p!=null && p.scale>.01f
            if(lamp.selfEnabled!=on)lamp.enabled=on
            if(on){
                val x=if(game.choice==NightWish.HOME)-p.x else p.x
                lamp.move(x,p.y,p.z).size(p.scale*(1f+.12f*tune))
                    .rotate(yaw=p.turn,roll=6f*sin(elapsed*1.7f+i))
            }
        }
        // Follow a successful strike into the dial. The same pool becomes a spiral in the finale.
        for(i in motes.indices){
            val e=motes[i]
            val lane=i%3
            val a=(t-hitAt[lane]-.024f*(i/3))/.63f
            val on=(!lite || i<9) && (finale || a in 0f..1f)
            if(e.selfEnabled!=on)e.enabled=on
            if(!on)continue
            if(!finale){
                val p=points[lane]
                val arc=sin(PI.toFloat()*a)
                e.move(p.x*(1-a)+.035f*sin(i*2.4f)*arc,p.y+.176f*a+.064f*arc,
                    p.z+(-.88f-p.z)*a).size(.34f*arc+.01f)
            }else{
                val theta=.62f*elapsed+i*2.4f
                val v=(i/30f+elapsed*.097f)%1f
                val r=.29f+.47f*v
                e.move(cos(theta)*r,-.27f+v*.88f,-1.36f+.5f*r*sin(theta))
                    .size(.018f+(.42f+tune*.25f)*sin(v*PI.toFloat())).rotate(roll=t*44f+i*13f)
            }
        }
    }
}
