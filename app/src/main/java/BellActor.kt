package studio.northwindow.workshop.content

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.math.Vector3
import kotlin.math.*
import androidx.compose.runtime.*

internal class BellActor(private val s:Studio,private val festival:Festival){
    private val art=s.art
    private var feedLean=0f
    private var feedProgress=0f
    private var feedCooldown=-10f
    private var feedJoyUntil=-10f
    private var deerX=-.316f
    private var deerZ=-1.1f
    private var deerYaw=22f
    var deerNibble=0f; private set
    var deerLookYaw=0f; private set
    var deerLookPitch=0f; private set
    var deerTiltRoll=0f; private set
    var deerEyeSquint=0f; private set
    private var patChimeCooldown=-10f

    private val deerShadow=art.model("shadow",s.story,mat=s.shadowMat).also{it.enabled=false}
    private val treat=art.model("starcookie",s.story).also{it.enabled=false}
    private val treatGlow=art.model("spark",s.story,"halo",BlendingMode.ADD).also{it.enabled=false}
    var peekBoxUntil=-10f

    private val touch=PetTouch()
    private var justFed=false
    private val scarf=art.model("redscarf",s.deer)
    private val bow=art.model("polarbow",s.face).move(.134f,.08f,.034f).rotate(roll=-16f)
    private val crown=art.model("wintercrown",s.face)
    private val carrot=art.model("carrot",s.story)
    private val snowNose=art.model("snowball",s.face).move(-.012f,-.012f,.163f).size(.40f)
    private val toy=art.model("snowball",s.deer)
    private val mystery=art.model("decgift",s.face).move(0f,-.103f,.208f).size(.48f)
    private val badge=art.model("northstar",s.deer).move(-.015f,.203f,.164f).size(.23f)
    private val spark=List(7){art.model("glitter",s.deer)}
    private var lastEarned=-10f
    private var lastKind:Kindness?=null
    private var movedAt=s.t
    private var carrotAt=-10f
    private var chaseAt=-10f
    private var chaseDir=1f
    private var greeting=s.t
    private var sleepy=0f
    var friend by mutableStateOf(read())
        private set
    val following get()=s.t-carrotAt in 0f..7f
    init {s.hit(mystery,108,.29f,.26f,.23f)}
    private fun read()=Friendship.read(s.prefs.getString("friend.${s.slot}",null))
    private fun save(f:Friendship){
        if(s.preview || f==friend)return
        friend=f
        s.prefs.edit().putString("friend.${s.slot}",f.encode()).apply()
    }
    fun reset(){
        friend=read();lastKind=null
        touch.reset();justFed=false
        movedAt=s.t;greeting=s.t;sleepy=0f
        lastEarned=-10f;carrotAt=-10f;chaseAt=-10f;peekBoxUntil=-10f
        feedCooldown=-10f;feedJoyUntil=-10f;feedProgress=0f;feedLean=0f
        patChimeCooldown=-10f;deerX=-.316f;deerZ=-1.1f;deerYaw=22f
    }
    fun greet(){greeting=s.t;movedAt=s.t}
    private fun earn(k:Kindness,t:Float){
        movedAt=t
        if(s.preview || (lastKind==k && t-lastEarned<2.1f))return
        lastKind=k;lastEarned=t
        save(friend.earn(k))
        s.play(4,1f+friend.hearts*.022f)
    }
    fun wear(c:Costume){
        if(c.hearts>friend.hearts)return
        save(friend.wear(c));greet();s.play(0)
    }
    fun gift(){
        if(!friend.available || s.preview)return
        save(friend.open());s.spells.cast(Spell.BLOOM,s.deer.convertPositionTo(Vector3(0f,.44f,.09f),s.root))
        s.play(8);greet()
    }
    fun pet(t:Float){
        patChimeCooldown=t+1.35f
        s.onFeedComplete()
        earn(Kindness.PAT,t)
    }
    fun fed(t:Float){
        feedCooldown=t+2.2f;feedJoyUntil=t+1.8f
        earn(Kindness.FEED,t)
    }
    fun lure(){
        carrotAt=s.t;earn(Kindness.CARROT,s.t)
    }
    fun chase(t:Float,x:Float){
        chaseDir=if(x>deerX)1f else -1f
        chaseAt=t;earn(Kindness.FETCH,t)
    }
    fun call(){greet();s.play(4)}
    fun reaction(t:Float){

        val costume=friend.look
        scarf.enabled=costume==Costume.RED
        bow.enabled=costume==Costume.BOW
        crown.enabled=costume==Costume.CROWN
        mystery.enabled=friend.available && !s.preview && !s.cleanMode
        badge.enabled=friend.opened
        badge.rotate(roll=sin(t*3f)*9f)
        val u=t-chaseAt
        snowNose.enabled=u in 1.5f..4.1f
        toy.enabled=u in 0f..1.5f
        if(toy.selfEnabled){
            val a=(u/1.5f).coerceIn(0f,1f)
            toy.move(chaseDir*(1f-a)*.24f,.075f+.11f*abs(sin(a*9.42f))+.22f*a*a*a,.19f)
                .size(.82f-.4f*a)
        }
        spark.forEachIndexed{i,e->
            val v=(t-lastEarned-i*.071f)/1.18f
            e.enabled=v in 0f..1f
            if(e.selfEnabled)e.move(.21f*sin(i*2.4f+v),.29f+v*.43f,.1f+.12f*cos(i*2.4f))
                .size(.85f*sin(v*PI.toFloat())).rotate(roll=v*215f)
        }
    }

    fun update(t:Float,dt:Float,k:Float,cx:Float,floor:Float,cz:Float,h:Float,
        palms:List<Vector3>,wandTip:Vector3?,headLocal:Vector3?,live:Boolean,
        deerGrow:Float,finaleActive:Boolean,age:Float,pulse:Float):Vector3? {
        reaction(t)
        val open=s.expanded
        val show=k>.035f
        // Alive Reindeer "Bell": palm feeding + eye-contact tracking + fingertip head-patting
        val baseDeerX=-.316f*(1-k)+(cx-(if(s.compact).97f else 1.15f)*h)*k
        val baseDeerY=(-.168f)*(1-k)+(floor+.026f*h)*k
        val baseDeerZ=-1.1f*(1-k)+(cz+.22f*h)*k
        val deerScale=(.402f*(1-k)+k*1.7f*h)*max(.01f,if(k>.2f) deerGrow else 1f)
        val feedRange=.68f+.55f*k*h
        val headY=baseDeerY+.34f*deerScale
        val feedPalm=if(following || !live || (s.hasChapter(1) && (!open || s.loadedMail || s.mailed)))null else palms.minByOrNull { p->
            val dx=p.x-baseDeerX;val dy=p.y-headY;val dz=p.z-baseDeerZ
            sqrt(dx*dx+dy*dy+dz*dz)
        }?.takeIf { p->
            val dx=p.x-baseDeerX;val dy=p.y-headY;val dz=p.z-baseDeerZ
            sqrt(dx*dx+dy*dy+dz*dz)<feedRange
        }
        if(feedPalm==null)justFed=false
        val feeding=!justFed && feedPalm!=null && t>feedCooldown && live
        if(feeding){
            val p=s.nearHead(feedPalm!!,.22f)
            treat.enabled=true;treatGlow.enabled=true
            treat.move(p.x,p.y+.042f,p.z).size(.95f+.12f*sin(t*8f)).rotate(yaw=t*85f,pitch=14f)
            treatGlow.move(p.x,p.y+.042f,p.z).size(.55f+.18f*sin(t*7f))
            feedLean=min(1f,feedLean+dt*4.2f)
            feedProgress+=dt
            if(feedProgress>=.95f){
                feedProgress=0f
                justFed=true;festival.feedJoy(t,p)
            }
        }else{
            if(treat.selfEnabled)treat.enabled=false
            if(treatGlow.selfEnabled)treatGlow.enabled=false
            feedLean=max(0f,feedLean-dt*3.2f)
            feedProgress=max(0f,feedProgress-dt*1.8f)
        }

        var targetDeerX=baseDeerX
        var targetDeerZ=baseDeerZ
        var targetYaw=22f
        val welcome=(1f-(t-greeting)/3.1f).coerceIn(0f,1f)
        val fetch=t-chaseAt
        val stepSize=(1f-k)*.13f+k*h*(if(s.compact).12f else .28f)
        carrot.enabled=following
        if(following){
            val p=palms.firstOrNull() ?: Vector3(baseDeerX+.12f*sin((t-carrotAt)*2.6f),headY,baseDeerZ+.21f)
            val v=s.nearHead(p,.29f)
            carrot.move(v.x,v.y+.07f,v.z).rotate(roll=sin(t*6f)*14)
            targetDeerX+=stepSize*((v.x-baseDeerX)*4f).coerceIn(-1f,1f)
            targetDeerZ+=stepSize*((v.z-baseDeerZ)*4f).coerceIn(-1f,1f)
            targetYaw=atan2(v.x-baseDeerX,max(.09f,v.z-baseDeerZ))*57.29578f
            movedAt=t
        }else if(fetch in 0f..2.2f){
            targetDeerX+=stepSize*chaseDir*sin(fetch*2.86f)
            targetDeerZ+=stepSize*sin(fetch*1.428f)
            targetYaw=chaseDir*cos(fetch*2.86f)*29f
        }else if(feedPalm!=null && feedLean>.01f){
            val dx=feedPalm.x-baseDeerX;val dz=feedPalm.z-baseDeerZ
            val distXZ=max(.001f,hypot(dx,dz))
            val maxReach=.24f*(1-k)+(if(s.compact).08f else .38f)*k*h
            val step=min(maxReach,max(0f,distXZ-.18f))*feedLean
            targetDeerX=baseDeerX+dx/distXZ*step
            targetDeerZ=min(-.34f,baseDeerZ+dz/distXZ*step)
            targetYaw=(atan2(dx,dz)*180f/PI.toFloat()).coerceIn(-65f,75f)
        }else if(t<peekBoxUntil && show){
            val peek=sin(((peekBoxUntil-t)/2.6f)*PI.toFloat())
            targetDeerX=baseDeerX-(if(s.compact).05f else .22f)*h*peek
            targetYaw=22f-48f*peek
        }else if(headLocal!=null){
            // Gentle polite step-back if player physically walks right into Bell
            val hdx=deerX-headLocal.x;val hdz=deerZ-headLocal.z
            val hDist=hypot(hdx,hdz)
            if(!s.compact && hDist in .02f..(.42f)){
                val push=(.42f-hDist)*.6f
                targetDeerX=baseDeerX+(hdx/hDist)*push
                targetDeerZ=min(-.34f,baseDeerZ+(hdz/hDist)*push)
            }
        }
        if(welcome>0f && friend.hearts>0 && !following)targetDeerZ+=stepSize*welcome
        val deerLerp=min(1f,dt*6.5f)
        deerX+=(targetDeerX-deerX)*deerLerp
        deerZ+=(targetDeerZ-deerZ)*deerLerp
        deerYaw+=(targetYaw-deerYaw)*deerLerp
        if(k>.96f){
            val (x,z)=bellBounds((deerX-cx)/h,(deerZ-cz)/h,s.compact)
            deerX=cx+h*x
            deerZ=cz+h*z
        }

        // Eye-contact head tracking & fingertip head-patting
        val deerHeadWorld=Vector3(deerX,baseDeerY+.42f*deerScale,deerZ)
        val patTouch=wandTip?.let {
            val dx=it.x-deerHeadWorld.x;val dy=it.y-deerHeadWorld.y;val dz=it.z-deerHeadWorld.z
            sqrt(dx*dx+dy*dy+dz*dz)<(.070f+.215f*deerScale)
        } ?: false
        var goalSquint=0f
        var goalTilt=0f
        var goalLookYaw=0f
        var goalLookPitch=0f
        if(touch.sample(patTouch && live,dt)){pet(t);s.north.collect(PolarStep.BELL)}
        if((patTouch || t<patChimeCooldown) && live){
            goalSquint=1f
            goalTilt=14f+4f*sin(t*7f)
            goalLookPitch=-8f
            movedAt=t
        }else if(headLocal!=null){
            val vx=headLocal.x-deerHeadWorld.x
            val vy=headLocal.y-deerHeadWorld.y
            val vz=headLocal.z-deerHeadWorld.z
            val hd=sqrt(vx*vx+vy*vy+vz*vz)
            if(hd in .25f..1.65f){
                val worldYaw=atan2(vx,vz)*180f/PI.toFloat()
                var relYaw=worldYaw-deerYaw
                while(relYaw>180f)relYaw-=360f
                while(relYaw<-180f)relYaw+=360f
                goalLookYaw=relYaw.coerceIn(-34f,34f)
                goalLookPitch=(-atan2(vy,max(.15f,hypot(vx,vz)))*180f/PI.toFloat()).coerceIn(-22f,18f)
                goalTilt=sin(t*1.25f)*8f
            }
        }
        val tired=live && !finaleActive && t-movedAt>36f && !feeding && !friend.available && !s.preview
        sleepy+=((if(tired)1f else 0f)-sleepy)*min(1f,dt*(if(tired)1.6f else 6f))
        if(following){goalLookYaw=0f;goalLookPitch=sin(t*3f)*8f}
        if(sleepy>.01f){
            goalSquint=max(goalSquint,sleepy)
            goalLookPitch+=(26f+3f*sin(t*1.9f)-goalLookPitch)*sleepy
            goalTilt+=(18f-goalTilt)*sleepy
        }
        val headLerp=min(1f,dt*7f)
        deerEyeSquint+=(goalSquint-deerEyeSquint)*headLerp
        deerTiltRoll+=(goalTilt-deerTiltRoll)*headLerp
        deerLookYaw+=(goalLookYaw-deerLookYaw)*headLerp
        deerLookPitch+=(goalLookPitch-deerLookPitch)*headLerp

        deerNibble=if(feeding) (.5f+.5f*sin(t*13f))*feedLean else 0f
        val joy=if(t<feedJoyUntil)((feedJoyUntil-t)/1.8f).coerceIn(0f,1f) else if(finaleActive) .45f else 0f
        val jump=maxOf(pulse*abs(sin(age*6)),joy*abs(sin(t*7.5f))*.85f,
            if(fetch in 0f..1.5f).65f*abs(sin(fetch*6.283f)) else 0f,
            if(friend.hearts>0).59f*welcome*abs(sin(welcome*9.42f)) else 0f)
        val sway=if(feeding || sleepy>.1f)0f else s.music.bassLight
        s.deer.move(deerX,baseDeerY+(jump*.31f+sway*.035f)*h,deerZ).size(deerScale)
            .rotate(yaw=deerYaw,roll=jump*14+sway*6f*sin(t*3f))
        s.face.move(0f,.326f-(.051f+.006f*sin(t*2f))*sleepy,.03f+.027f*sleepy)
        deerShadow.enabled=show
        if(deerShadow.selfEnabled){
            deerShadow.move(deerX,floor+.004f,deerZ).size(.62f*h*(1f-jump*.35f).coerceAtLeast(.4f))
        }
        s.hoof.rotate(roll=24f+sleepy*83f+sin(t*6)*(10+36*max(jump,max(pulse,feedLean*.6f))))
        s.bells.forEachIndexed {i,e->e.rotate(roll=sin(t*4+i*.3f)*7+sin(age*17)*max(pulse,max(joy,deerEyeSquint))*32)}

        return feedPalm
    }
}
