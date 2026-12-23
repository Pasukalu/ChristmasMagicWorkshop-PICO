package studio.northwindow.workshop.content

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.resource.BlendingMode
import kotlin.math.*

internal class VillageFestival(private val s:Studio,private val deck:Entity,scene:Entity){
    private val art=s.art
    private val v get()=s.village
    private val sky=s.group(deck)
    private val sun=art.model("sundial",sky)
    private val moon=art.model("moon",sky)
    private val glow=art.model("spark",sky,"halo",BlendingMode.ADD)
    private val aurora=art.model("veil310",sky,blend=BlendingMode.FADE)
    private val stars=List(19){i->
        val x=1.43f*sin(i*2.4f)
        val y=1.05f+.34f*sin(i*7.1f)
        art.model(if(i%6==0)"star310" else "flake",sky).move(x,y,-.83f)
    }
    private val flakes=List(76){art.model("flake",deck)}
    private val walkers=List(3){s.group(deck)}
    private val figures=listOf("baker","helper","frost").mapIndexed{i,name->
        art.model(name,walkers[i]).also{
            art.model("shadow",walkers[i],mat=s.shadowMat).size(.16f)
        }
    }
    private val feet=List(6){art.model("boot310",walkers[it/2])}
    private val hello=List(3){art.model("star310",walkers[it])}
    private val targets=walkers.mapIndexed{i,e->s.group(e).move(0f,.14f,0f).also{s.hit(it,165+i,.15f,.28f,.13f)}}
    private val greeting=FloatArray(3){-5f}
    private val flight=s.group(deck)
    private val sleigh=art.model("sleigh",flight)
    private val rider=art.model("noel",sleigh).move(.067f,.134f,.008f)
    private val stag=art.model("stag",flight)
    private val trail=List(10){art.model("star310",flight)}
    private val present=art.model("decgift",deck)
    private val shine=art.model("spark",present,"halo",BlendingMode.ADD).move(0f,.07f,0f).size(3f)
    private val pickup=s.group(present).also{s.hit(it,164,.30f,.30f,.27f)}
    private val visitSign=StageLabel(s,scene,164,0f,.25f,-1.12f,1.12f)
    private val returnSign=StageLabel(s,scene,169,.36f,.25f,-1.12f,.66f)
    private val forest=art.model("outskirts",deck)
    private val cab=s.group(scene)
    init{art.model("cab310",cab).move(0f,-.045f,-.035f)}
    private val start=StageLabel(s,cab,160,-.117f,-.113f,-.46f,.189f)
    private val pace=StageLabel(s,cab,161,-.039f,-.113f,-.46f,.189f)
    private val bell=StageLabel(s,cab,163,.117f,-.113f,-.46f,.189f)
    private val stop=StageLabel(s,cab,162,.039f,-.113f,-.46f,.189f)
    private val route=StageLabel(s,cab,170,0f,.30f,-.92f,1.04f)
    private val steam=List(6){art.model("flake",cab)}
    private val bursts=List(36){art.model("spark",cab,"halo",BlendingMode.ADD).also{it.enabled=false}}
    private fun finale(age:Float){
        bursts.forEachIndexed{i,e->
            val j=i/12
            val u=(age-j*.81f)/1.65f
            e.enabled=u in 0f..1f && (!s.evening.budget || i%2==0)
            if(e.selfEnabled){
                val a=i*PI.toFloat()/6+j*.41f
                val r=.48f*u*(2-u)
                e.move((j-1)*.72f+r*cos(a),.93f+.23f*(j%2)+r*sin(a)-.32f*u*u,-2.3f)
                    .size(1.5f*sin(PI.toFloat()*u))
            }
        }
    }
    private var last:VillagePlan?=null
    private var paths=emptyList<Walk>()
    private var hour=12
    private var refreshAt=-1f
    private val ornaments=mutableMapOf<Int,List<Entity>>()
    private val decoration=mutableMapOf<Int,String>()
    private val props=listOf("","ruby310","ice310","sun310","star310")
    private val hanging=mutableMapOf<Pair<Int,Int>,Entity>()
    fun close(){listOf(start,pace,bell,stop,route,visitSign,returnSign).forEach{it.close()}}
    fun greet(i:Int){greeting[i]=s.t;s.play(9+i)}
    fun decorate(i:Int,tree:Entity){
        val charms=v.life.charms
        if(decoration[i]==charms)return
        val slots=ornaments.getOrPut(i){List(12){j->
            val row=j/4
            val a=(j%4-1.5f)*.72f
            val r=.137f+row*.047f
            s.group(tree).move(sin(a)*r,.60f-row*.215f,cos(a)*r).rotate(yaw=a*57.29578f)
        }}
        slots.forEachIndexed{j,node->
            val choice=charms[j].digitToInt()
            node.enabled=choice>0
            if(choice>0)for(k in 1..4){
                val key=(i*12+j) to k
                if(choice==k)hanging.getOrPut(key){art.model(props[k],node)}.enabled=true
                else hanging[key]?.enabled=false
            }
        }
        decoration[i]=charms
    }
    fun frame(plan:VillagePlan,t:Float,dt:Float,display:Boolean,board:Entity){
        val ride=v.ride
        val viewing=display && !Desk.visible && ride==null
        forest.enabled=ride!=null
        cab.enabled=ride!=null
        if(ride!=null){
            val origin=v.seat
            cab.move(origin.x,origin.y,origin.z)
            val previous=ride.laps
            val pose=ride.tick(dt)
            if(ride.finishLap(previous,t)){
                greeting.fill(t)
                s.play(10,.84f)
                s.play(8)
                if(!s.preview)s.prefs.edit().putBoolean("auroraTicket.${s.slot}",true).apply()
            }
            val age=t-ride.finaleAt
            finale(age)
            val away=pose.local(GroundPoint(0f,0f))
            val k=3.4f
            board.move(origin.x+away.x*k,origin.y-(.084f+.249f)*k,origin.z+away.z*k)
                .size(k).rotate(yaw=pose.heading*57.29578f)
            start.show(if(ride.running)"暂停" else "发车",!ride.running)
            pace.show(if(ride.brisk)"换慢车" else "加速")
            bell.show("鸣铃")
            stop.show("下车",true)
            route.show(if(age<5f && !s.preview)"极光列车纪念票已收藏 · 下车" else (if(v.sampleRide)"示范线" else "雪村号")+"  ·  第 ${ride.laps+1} 圈  ·  下车")
            steam.forEachIndexed{i,e->
                val u=(t*.81f+i/6f)%1f
                e.enabled=ride.running && !s.evening.budget
                if(e.selfEnabled)e.move(.026f*sin(6*u+i),-.07f+.41f*u,-1.024f+.13f*u).size(5f*sin(PI.toFloat()*u))
            }
        }
        if(t>refreshAt){hour=java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);refreshAt=t+25f}
        val weather=v.life.sky.resolve(hour)
        val night=weather==VillageSky.LIGHTS
        val wind=weather==VillageSky.FLURRY
        sky.enabled=display
        sun.enabled=!wind && !night
        moon.enabled=night
        glow.enabled=!wind
        aurora.enabled=night
        val rise=if(weather==VillageSky.DAWN).54f else .97f
        sun.move(-.91f,rise,-.74f).size(if(weather==VillageSky.DAWN).92f else .63f)
        moon.move(.98f,1.13f,-.67f).size(.78f)
        glow.move(if(night).98f else -.91f,if(night)1.13f else rise,-.75f).size(4f+.28f*sin(t))
        if(night)aurora.move(-.16f+.09f*sin(.23f*t),.85f+.045f*sin(.45f*t),-.12f)
            .rotate(yaw=sin(t*.23f)*6,roll=sin(t*.32f)*3)
        stars.forEachIndexed{i,star->
            star.enabled=night && (!s.evening.budget || i%3==0)
            if(star.selfEnabled)star.size((if(i%6==0).36f else 1.54f)*(.75f+.25f*sin(2*t+i)))
        }
        val count=if(!display){if(s.w.snow)24 else 0}else when(weather){
            VillageSky.FLURRY->76;VillageSky.DAWN->8;VillageSky.LIGHTS->32;else->18
        }
        flakes.forEachIndexed{i,e->
            e.enabled=i<(if(s.evening.budget)count/3 else count)
            if(e.selfEnabled){
                val u=(t*(if(wind).31f else .12f)+i*.618f)%1f
                e.move(1.28f*sin(i*4.95f+.07f*t)+(if(wind).65f else .1f)*(u-.5f),
                    1.34f*(1-u),.78f*cos(i*2.4f)).size(.65f+i%4*.27f)
            }
        }
        if(display && last!==plan){paths=patrols(plan);last=plan}
        walkers.forEachIndexed{i,w->
            w.enabled=display && v.life.people && i<paths.size
            if(!w.selfEnabled)return@forEachIndexed
            targets[i].enabled=viewing
            val path=paths[i]
            val phase=t*(.38f+i*.045f)+i*2.4f
            val p=path.start.mix(path.end,.5f+.5f*sin(phase))
            val wave=(t-greeting[i]) in 0f..1.8f
            val stride=if(wave)0f else sin(phase*16)*abs(cos(phase))
            w.move(p.x,.006f,p.z).rotate(yaw=if(wave)0f else 68f*tanh(4*cos(phase)))
            figures[i].move(0f,.016f+abs(stride)*.008f,0f).rotate(roll=if(wave)12f*sin(12*t) else stride*3)
            for(j in 0..1){
                val a=if(j==0)-1f else 1f
                feet[2*i+j].move(a*.023f,max(0f,a*stride)*.02f,.028f*stride*a)
            }
            hello[i].enabled=wave
            if(wave)hello[i].move(0f,.363f+.03f*sin(t*6),0f).rotate(yaw=t*174)
        }
        val u=v.visit
        returnSign.show(if(viewing)"回到工坊" else "")
        visitSign.show(when{
            !viewing->""
            u>=9f->"拆开礼物  ·  金星挂件"
            u>=0f->"圣诞老人来啦"
            v.life.visits>0->"金星已收藏"
            else->""
        },u>=9f)
        flight.enabled=u in 0f..10f
        present.enabled=u>=6f
        if(flight.selfEnabled){
            val x=when{u<4f->-1.96f+1.81f*sin(u*.392699f);u<7f->-.15f;else->-.15f+.24f*(u-7f).pow(2)}
            val y=.96f+.36f*((u-5f)/5).pow(2)+.025f*sin(u*3)
            flight.move(x,y,.23f+.21f*sin(u*.52f)).rotate(yaw=-27f,roll=5*cos(u*1.4f))
                .size(1.28f*min(1f,min(u,10f-u)*2).coerceAtLeast(.01f))
            stag.move(.406f,.045f+.025f*sin(6*u),0f).rotate(roll=6*sin(6*u))
            rider.rotate(yaw=48f,roll=8*sin(5*u))
            trail.forEachIndexed{i,e->e.move(-.23f-i*.047f,.06f+.05f*sin(t*5+i),.05f*cos(i+t)).size(.32f+.14f*sin(t*7+i))}
        }
        if(present.selfEnabled){
            val f=((u-6f)/3f).coerceIn(0f,1f)
            present.move(-.06f*(1-f),1f-.64f*f*f+.02f*sin(t*4),.39f+.32f*f).rotate(yaw=t*45).size(1.24f)
            shine.size(2.9f+.48f*sin(t*4))
            pickup.enabled=u>=9f
        }
    }
}
