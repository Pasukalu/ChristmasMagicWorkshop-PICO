package studio.northwindow.workshop.content

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.math.Vector3
import kotlin.math.*

internal enum class IntroPhase { COUNTDOWN, SCAN_RADAR, WAITING_WAND, BLOOMING, DONE }

private const val FIR_Y=.27f
private const val FIR_Z=-.052f
private const val STAR_Y=1.995f

/** Full-room 360-degree MR spatial wonderland. No skybox or camera-relative backdrop. */
internal class Festival(private val s:Studio){
    private val art=s.art
    private val garden=s.group()
    private val drift=art.model("drift",garden)
    private val firShadow=art.model("shadow",garden,mat=s.shadowMat).size(1.38f)
    private val hearthShadow=art.model("shadow",garden,mat=s.shadowMat).move(1.72f,.002f,-.32f).size(1.12f)
    private val bunnyShadow=art.model("shadow",garden,mat=s.shadowMat).move(1.085f,.002f,.23f).size(.52f)
    private val boxSnow=List(5){art.model("snowbank",garden)}
    private val boxShadows=List(5){ art.model("shadow",garden,mat=s.shadowMat).size(.44f) }

    private val hearth=s.group(garden).move(1.72f,.022f,-.32f).rotate(yaw=-24f).size(.73f)
    private val fireSnow=art.model("snowbank",hearth).move(.07f,-.02f,0f).size(.59f)
    private val fire=art.model("fireplace",hearth)
    private val socks=art.model("stockings",hearth)
    private val flames=List(3){art.model("flame$it",hearth).move((it-1)*.076f,.218f,.046f)}
    private val warmth=art.model("spark",hearth,"halo",BlendingMode.ADD).move(0f,.32f,.21f)
    private val fir=s.group(garden)
    val bell=BellActor(s,this)
    val charms=TreeCharms(s,fir)
    private val tree=art.model("fir",fir)
    private val star=art.model("northstar",fir).move(0f,STAR_Y,0f)
    var starWorld=Vector3.ZERO
        private set
    private val glow=art.model("spark",fir,"halo",BlendingMode.ADD).move(0f,2f,.04f)
    private val lamps=List(23){i->
        val layer=i%8
        val a=.37f+(i/8)*1.13f+layer*.21f
        val r=.616f-.06f*layer
        art.model("spark",fir,"halo",BlendingMode.ADD)
            .move(r*cos(a),.33f+layer*.196f+.046f*sin(a*5+layer),r*sin(a))
    }
    private val bunny=s.group(garden)
    private val bird=s.group()
    private val body=art.model("robin",bird)
    private val l=art.model("robinwing0",body).move(-.022f,.042f,-.002f)
    private val r=art.model("robinwing1",body).move(.022f,.042f,-.002f)
    private val dust=List(44){art.model("glitter",s.story)}
    private val gustFlakes=List(36){art.model("flake",s.story).also{it.enabled=false}}
    private val wandFlake=art.model("wandflake",s.story).also{it.enabled=false}
    private val wandHalo=art.model("spark",s.story,"halo",BlendingMode.ADD).also{it.enabled=false}
    private val wandTrail=List(14){art.model("glitter",s.story).also{it.enabled=false}}
    private val trailPos=Array(14){Vector3(0f,-.06f,-.72f)}
    private var trailHead=0
    private var trailTimer=0f
    private val countdownStars=List(3){art.model("wandflake",s.story).also{it.enabled=false}}
    private val giftCane=art.model("candycane",s.story).also{it.enabled=false}
    private var caneTime=-20f
    private var caneOrigin=Vector3.ZERO
    private val wishOrb=art.model("spark",s.story,"halo",BlendingMode.ADD).also{it.enabled=false}
    private val wishCore=art.model("glitter",s.story).also{it.enabled=false}
    private val handFlakes=List(3){art.model("flake",s.story).also{it.enabled=false}}
    private val landingMarks=List(16){art.model("glitter",s.story).also{it.enabled=false}}

    // 3D Flying Stocking Parchment Letter
    private val letterGroup=s.group().also{it.enabled=false}
    private val letterMesh=art.model("letter3d",letterGroup,mat=s.letterMat)
    private val letterSpark=art.model("spark",letterGroup,"halo",BlendingMode.ADD).move(0f,0f,-.02f).size(1.6f)
    private var letterVisible=false
    private var letterSpawnT=-20f
    private var letterFrom=Vector3(0f,.2f,-1.1f)
    private var letterTarget=Vector3(0f,-.04f,-.76f)
    private var letterTargetYaw=0f
    private var lastLetterTap=-10f

    // Physical 3D Snowball Toss & Impact Decal
    private val flyingBall=art.model("snowball",s.story).also{it.enabled=false}
    private val snowSplat=art.model("wandflake",s.story).also{it.enabled=false}
    private var ballActive=false
    private var ballPos=Vector3.ZERO
    private var ballVel=Vector3.ZERO
    private var ballAge=0f
    private var splatTime=-20f
    private var splatPos=Vector3.ZERO
    private var splatYaw=0f
    private var splatPitch=0f

    // 360-degree MR room wonderland
    private val roomWrap=s.group().also{it.enabled=false}
    private val wallMounts=List(4){ i->
        val g=s.group(roomWrap)
        art.model(if(i%2==0)"wreath" else "wallstar",g)
        g
    }
    private val wallGlows=List(4){ i->
        art.model("spark",wallMounts[i],"halo",BlendingMode.ADD).move(0f,0f,.06f)
    }
    private val ceilingPendants=List(8){ art.model("icicle",roomWrap) }
    private val auroraCanopy=List(20){ art.model("spark",roomWrap,"halo",BlendingMode.ADD) }
    private val lanterns=List(2){
        val g=s.group(roomWrap)
        art.model("lantern",g)
        g
    }
    private val lanternShadows=List(2){ art.model("shadow",roomWrap,mat=s.shadowMat).size(.36f) }
    private val lanternGlows=List(2){ i->
        art.model("spark",lanterns[i],"halo",BlendingMode.ADD).move(0f,.14f,0f)
    }
    private val snowman=s.group(roomWrap).also { art.model("snowman",it) }
    private val manSnow=art.model("snowbank",roomWrap)
    private val snowmanShadow=art.model("shadow",roomWrap,mat=s.shadowMat).size(.52f)
    private val stormGroup=s.group().also{it.enabled=false}
    private val stormFlakes=List(96){art.model("flake",stormGroup)}
    private val surroundSnow=List(36){ art.model("flake",roomWrap) }
    private val wallPulse=FloatArray(4){-20f}
    private val lanternPulse=FloatArray(2){-20f}
    private var snowmanPulse=-20f
    private var snowmanWorldPos=Vector3(0f,-1f,1.3f)

    private val guide=PostGuide(s)
    private val pocket=s.group().also{it.enabled=false}
    private val pocketBase=art.model("base",pocket)
    private val pocketTree=art.model("spruce",pocket).size(.27f)
    private val littleHouse=s.group(pocket).move(-.117f,.012f,.119f).also{s.spells.registerCottage(it,.59f)}
    private val realHouse=s.group(garden).move(-1.246f,.047f,.51f).also{
        art.model("snowbank",it).move(.005f,-.021f,0f).size(.28f)
        s.spells.registerCottage(it,1.5f)
    }
    private val glass=art.model("globedome",pocket,mat=s.art.material("halo",BlendingMode.FADE,"glass")).size(5.8f).move(0f,-.4296f,0f)
    private val lights=List(6){i->
        val g=s.group(pocket)
        art.model("lamp",g).size(.86f)
        s.hit(s.group(g).move(0f,.10f,0f),100+i,.155f,.205f,.14f)
        g
    }
    private val miniGlow=lights.map{art.model("spark",it,"halo",BlendingMode.ADD).move(0f,.13f,.02f)}
    private var targets=emptyList<Int>()
    // roomWrap and story have identity transforms. Retain the exact origins sent to
    // the renderer so the pocket map and positional sound don't query ECS every frame.
    private val roomLights=Array(6){Vector3.ZERO}
    private fun placeLight(index:Int,x:Float,y:Float,z:Float){
        val p=roomLights[index]
        if(x!=p.x || y!=p.y || z!=p.z)roomLights[index]=Vector3(x,y,z)
    }
    private var lastAnchors=emptyList<Pair<Float,Float>>()
    private var miniLayout=emptyList<Pair<Float,Float>>()
    private val cargo=art.model("decgift",s.story).also{it.enabled=false}
    private var dropNear=false
    fun carry(p:Vector3){
        val q=pocket.convertPositionTo(Vector3(0f,.14f,0f),s.root)
        dropNear=hypot(p.x-q.x,p.y-q.y)<.21f && abs(p.z-q.z)<.36f && pocket.selfEnabled
        val v=if(dropNear)q else p
        cargo.enabled=true;cargo.move(v.x,v.y,v.z).size(if(dropNear).54f else .69f)
    }
    fun drop(commit:Boolean){
        if(commit && dropNear)s.loadParcel()
        cargo.enabled=false;dropNear=false
    }
    private val stamp=s.group().also{charms.stamp(it);it.enabled=false}
    private val postTrain=s.group(s.engine).move(.52f,.20f,0f).also{charms.stamp(it);it.enabled=false}
    private val parcel=art.model("decgift",pocket).move(0f,.042f,.18f).size(.51f)
    private val train=art.model("engine",pocket).move(0f,.016f,.19f).size(.5f)
    private var rewardSent=true
    private var finaleBeat=-1
    private var nextPing=0f
    private var lastRing=-20f
    private var palmTime=0f
    init{s.hit(s.group(pocket).move(0f,-.04f,0f),106,.62f,.14f,.6f)}
    fun close(){guide.close();charms.close()}
    fun restartScan(){introPhase=IntroPhase.SCAN_RADAR}
    fun resetSession(){
        hold.clear();cancel();skipIntro();wishFlying=false;wishCharge=0f;finaleUntil=-20f;rewardSent=true
        wishOrb.enabled=false;wishCore.enabled=false;ballActive=false;bell.reset()
        prevQuestMask=-1;chapterGiftT=-20f
        chapterHearthT=-20f;chapterLightT=-20f;trainBoostUntil=-10f;lastRing=-20f
        caneTime=-20f;gustTime=-20f;splatTime=-20f;palmTime=0f
        stamp.enabled=false;postTrain.enabled=false;pocket.enabled=false
        giftPopTime.fill(-20f);wallPulse.fill(-20f);lanternPulse.fill(-20f)
    }
    fun sendWish(time:Float){
        if(!s.readyForWish || wishFlying || time<finaleUntil)return
        hold.clear()
        wishOrigin=pocket.convertPositionTo(Vector3(0f,.18f,0f),s.root)
        wishFlying=true;wishFlightT=0f;wishCharge=0f;s.playSpatial(8,wishOrigin)
    }
    fun tapLight(i:Int,time:Float){
        val target=targets.getOrNull(i)?:return
        spell(target,time)
    }
    private fun pulseLight(id:Int,time:Float,pos:Vector3){
        val i=targets.indexOf(id)
        if(i<0 || time-lastRing<.22f)return
        lastRing=time
        s.ring(i,pos)
        s.play(8,.84f+i*.12f)
        nextPing=time+.8f
    }
    private fun pocketFrame(t:Float,dt:Float,cx:Float,cz:Float,palms:List<Vector3>){
        val ids=buildList {
            wallMounts.forEachIndexed{i,e->if(e.selfEnabled)add(75+i)}
            lanterns.forEachIndexed{i,e->if(e.selfEnabled)add(79+i)}
        }
        if(ids!=targets){targets=ids;s.resetRoute();s.targetCount=ids.size}
        val palm=if(s.mailed && !bell.following && !s.hauling)palms.firstOrNull() else null
        val p=if(palm!=null)s.nearHead(palm,.32f) else Vector3(-.37f,-.09f,-.94f)
        pocket.move(p.x,p.y+if(palm!=null).054f else 0f,p.z).size(if(palm!=null).33f else .36f)
        littleHouse.enabled=s.hasChapter(4)
        if(palm!=null && s.spells.snowPower<=0f && s.loadedMail && !s.hasChapter(8)){
            palmTime+=dt
            if(palmTime>.65f)s.unlockChapter(8,p)
        }else palmTime=0f
        parcel.enabled=s.loadedMail && !s.hasChapter(8)
        train.enabled=s.hasChapter(8)
        val anchors=ids.map { id->
            val q=roomLights[id-75]
            (q.x-cx) to (q.z-cz)
        }
        if(anchors!=lastAnchors){miniLayout=pocketMap(anchors);lastAnchors=anchors}
        lights.forEachIndexed{i,g->
            val id=ids.getOrNull(i)
            g.enabled=id!=null
            if(id!=null){
                val (x,z)=miniLayout[i]
                g.move(x,.025f,z)
                val hot=s.mailed && s.hasChapter(2) && !s.hasChapter(4) && s.route.step==i
                val lit=s.hasChapter(4) || i<s.route.step
                val power=if(hot)2.8f+sin(t*6f) else if(lit)1.5f else .28f
                miniGlow[i].size(power)
                val lamp=if(id<79)wallGlows[id-75] else lanternGlows[id-79]
                if(!lit)lamp.size(power)
                if(hot && t>nextPing && !s.cleanMode){
                    nextPing=t+6f;s.playSpatial(4,roomLights[id-75])
                }
            }
        }
    }
    private val snowfall=List(80){art.model("flake",garden)}
    private val garland=art.model("merry",garden)
    private val boxes=List(5){i->
        val side=if(i%2==0)1 else -1
        art.model("decgift",garden).move(side*(.76f+.16f*i),.105f,-.19f+i*.12f)
            .size(.95f+i*.07f).rotate(yaw=side*24f)
    }

    private var since=-20f
    private var kind=0
    private var lastOpen=false
    private var perched=false
    private var from=Vector3.ZERO
    private var bx=0f;private var by=0f;private var bz=-1.4f
    private var direction=1
    private var start=-100f
    private var cue=0
    private val moments=floatArrayOf(.85f,2.3f,4.1f,6.2f,8.6f,10.9f,13.1f)
    private val sequence=intArrayOf(10,60,61,62,64,63,60)
    private val snowStars=List(16){art.model("glitter",garden)}
    private var gustTime=-20f
    private var gustOrigin=Vector3.ZERO
    private var gustVel=Vector3.ZERO
    private var gustPower=0f
    var introPhase=if(s.guideStep<4) IntroPhase.SCAN_RADAR else IntroPhase.DONE
        private set
    private var introStart=0f
    private var introBloomStart=-100f
    private var wandTravel=0f
    private var lastWandPos:Vector3?=null
    private var introChimeStar=false
    private var introChimeGifts=0
    private val hold=WishHold()
    private var wishCharge=0f
    private var wishOrigin=Vector3(0f,-.05f,-.75f)
    private var wishFlying=false
    private var wishFlightT=0f
    private var trainBoostUntil=-10f
    private var bunnyJoyUntil=-10f
    private var finaleUntil=-20f
    private var chapterHearthT=-20f
    private var chapterGiftT=-20f
    private var chapterLightT=-20f
    private var prevQuestMask=-1
    private val giftPopTime=FloatArray(5){-20f}

    fun bloomElapsed(t:Float)=t-introBloomStart
    fun trainSpeed(t:Float)=when{
        t<finaleUntil -> 2.3f
        t<trainBoostUntil -> 2.8f
        else -> 1f
    }
    private fun easeOutBack(x:Float):Float {
        val u=x.coerceIn(0f,1f)-1f
        return (1f+2.7f*u*u*u+1.7f*u*u).coerceAtLeast(0f)
    }
    fun prepareCountdown(){
        cancel()
        introPhase=IntroPhase.COUNTDOWN
        wandFlake.enabled=false;wandHalo.enabled=false
        wandTrail.forEach { it.enabled=false }
    }
    fun startIntro(time:Float){
        cancel()
        introPhase=if(s.floor.scanning) IntroPhase.SCAN_RADAR else IntroPhase.WAITING_WAND
        introStart=time
        introBloomStart=-100f
        wandTravel=0f;lastWandPos=null
        introChimeStar=false;introChimeGifts=0
        countdownStars.forEach { it.enabled=false }
        s.expanded=false
    }
    fun startBloom(time:Float){
        if(introPhase==IntroPhase.BLOOMING || s.waitPermission || s.floor.scanning || s.guideStep==0)return
        introPhase=IntroPhase.BLOOMING
        introBloomStart=time
        introChimeStar=false;introChimeGifts=0
        countdownStars.forEach { it.enabled=false }
        if(!s.expanded)s.act(10) else s.refresh()
        s.play(2);s.play(8)
    }
    fun skipIntro(){
        introPhase=IntroPhase.DONE
        wandFlake.enabled=false;wandHalo.enabled=false
        wandTrail.forEach { it.enabled=false }
        countdownStars.forEach { it.enabled=false }
    }
    fun cancel(){start=-100f;cue=sequence.size}
    fun playing(t:Float)=(t-start in 0f..15.5f) || (t<finaleUntil)
    fun begin(t:Float){start=t;cue=0;spell(62,t)}
    fun tick(t:Float){
        if((t-start in 0f..15.5f) && cue<sequence.size && t-start>=moments[cue]){
            val id=sequence[cue++]
            if(id==10){if(!s.expanded)s.act(10)}else spell(id,t)
        }
    }

    fun spawnLetter3d(time:Float,originPos:Vector3?=null){
        val hearthWorld=originPos ?: hearth.convertPositionTo(Vector3(0f,.45f,.18f),s.root)
        letterFrom=hearthWorld
        val headPose=s.head.latestData?.hmdPose
        if(headPose!=null){
            val hp=s.root.convertPositionFrom(headPose.position,null)
            val fwdWorld=headPose.rotation.rotateVector(Vector3(0f,0f,-1f))
            val length=hypot(fwdWorld.x,fwdWorld.z)
            val tipWorld=headPose.position+if(length>.05f)Vector3(fwdWorld.x*.55f/length,0f,fwdWorld.z*.55f/length) else Vector3(0f,0f,-.74f)
            val tipLocal=s.root.convertPositionFrom(tipWorld,null)
            letterTarget=Vector3(tipLocal.x,hp.y-.042f,tipLocal.z)
            letterTargetYaw=atan2(hp.x-letterTarget.x,hp.z-letterTarget.z)*180f/PI.toFloat()
        }else{
            letterTarget=Vector3(0f,-.042f,-.55f)
            letterTargetYaw=0f
        }
        letterVisible=true
        letterSpawnT=time
        s.playSpatial(7,hearthWorld)
    }
    fun hideLetter3d(){
        letterVisible=false
        letterGroup.enabled=false
    }

    fun onHandThrowOrGust(origin:Vector3,vel:Vector3,power:Float,time:Float){
        snowGust(origin,vel,power,time)
        val spd=sqrt(vel.x*vel.x+vel.y*vel.y+vel.z*vel.z)
        if(introPhase==IntroPhase.DONE && !ballActive && spd>1.18f){
            ballActive=true;ballAge=0f;bell.chase(time,origin.x)
            ballPos=origin
            val boost=1.35f
            ballVel=Vector3(
                (vel.x*boost).coerceIn(-4.2f,4.2f),
                (vel.y*boost+.85f).coerceIn(-.5f,3.4f),
                (vel.z*boost).coerceIn(-4.2f,4.2f)
            )
        }
    }

    fun snowGust(origin:Vector3,vel:Vector3,power:Float,time:Float,player:Boolean=true){
        gustTime=time;gustOrigin=origin;gustVel=vel;gustPower=power
        if(!s.w.snow && player)s.evening.setWeather(true)
        s.playSpatial(5,origin)
        if(!player || introPhase!=IntroPhase.DONE)return
        // Waving snow near the snowman awakens Chapter 2 (Winter Gifts)!
        val dx=origin.x-snowmanWorldPos.x;val dz=origin.z-snowmanWorldPos.z
        if(!s.north.hunting && s.expanded && snowman.selfEnabled && (hypot(dx,dz)<1.85f || -dx*vel.x-dz*vel.z>hypot(dx,dz)*.6f))s.completeSnow(snowmanWorldPos)
    }

    fun feedJoy(time:Float,point:Vector3?=null){
        val p=point?:s.deer.convertPositionTo(Vector3(0f,.28f,.12f),s.root)
        bell.fed(time)
        kind=62;since=time;from=p
        s.playSpatial(6,p)
        snowGust(p,Vector3(0f,.65f,-.25f),.8f,time,false)
        s.onFeedComplete()
    }

    init{
        // Keep the tree tap volume inside the hanging ornaments, including the narrow crown.
        s.hit(s.group(fir).move(0f,.59f,0f),60,.56f,1.02f,.54f)
        s.hit(s.group(fir).move(0f,1.62f,0f),60,.30f,1.04f,.30f)
        art.model("bunny",bunny)
        s.hit(s.group(bunny).move(0f,.24f,0f),61,.35f,.56f,.28f)
        s.hit(s.group(s.deer).move(0f,.277f,0f),62,.412f,.569f,.301f)
        s.hit(s.group(bird).move(0f,.044f,0f),63,.15f,.142f,.128f)
        s.hit(s.group(hearth).move(0f,.51f,0f),66,.76f,1f,.44f)
        boxes.forEachIndexed { i,it-> s.hit(it,70+i,.22f,.21f,.20f) }
        wallMounts.forEachIndexed { i,w-> s.hit(s.group(w),75+i,.48f,.48f,.16f) }
        lanterns.forEachIndexed { i,l-> s.hit(s.group(l).move(0f,.16f,0f),79+i,.24f,.34f,.24f) }
        s.hit(s.group(snowman).move(0f,.32f,0f),81,.36f,.64f,.36f)
        s.hit(letterMesh,82,.46f,.26f,.06f)
        s.hit(wandFlake,30,.18f,.18f,.12f)
        garden.enabled=false
    }

    fun spell(id:Int,time:Float,point:Vector3?=null){
        if(id==62 && point==null && s.expanded && introPhase==IntroPhase.DONE){
            if(!s.hasChapter(1))feedJoy(time) else if(!playing(time))bell.pet(time)
            if(!playing(time))return
        }
        if(id==60 && point==null && s.readyForWish){sendWish(time);return}
        if(id==82){
            if(time-lastLetterTap<.52f){ lastLetterTap=-10f;s.closeStockingReply() }
            else { lastLetterTap=time;s.openStockingReply(letterTarget) }
            return
        }
        kind=id;since=time
        val source=when(id){
            61->bunny
            62->s.bells[1]
            63->bird
            66->warmth
            64->boxes[0]
            in 70..74->boxes[id-70]
            in 75..78->wallMounts[id-75]
            79,80->lanterns[id-79]
            81->snowman
            else->if(s.expanded)star else s.rig
        }
        val pos=point?:source.convertPositionTo(Vector3.ZERO,s.root)
        from=pos
        if(id==60)direction*=-1
        if(id==66){ s.openStockingReply(pos);return }
        if(id in 75..78){
            wallPulse[id-75]=time
            pulseLight(id,time,pos)
            s.playSpatial(4,pos);return
        }
        if(id==79 || id==80){
            lanternPulse[id-79]=time
            pulseLight(id,time,pos)
            s.playSpatial(7,pos);return
        }
        if(id==81){
            snowmanPulse=time
            s.completeSnow(pos)
            snowGust(Vector3(pos.x,pos.y+.45f,pos.z),Vector3(0f,.6f,-.3f),.85f,time)
            s.playSpatial(1,pos);return
        }
        if(id in 70..74){
            s.loadParcel()
            val gi=id-70
            giftPopTime[gi]=time
            caneTime=time;caneOrigin=pos
            if(!s.north.hunting)s.completeSnow(pos)
            when(gi){
                0->s.playSpatial(4,pos)
                1->{trainBoostUntil=time+3.2f;s.playSpatial(1,pos)}
                2->{bell.peekBoxUntil=time+2.6f;s.playSpatial(4,pos)}
                3->snowGust(pos,Vector3(0f,.85f,-.18f),.95f,time)
                4->{bunnyJoyUntil=time+2.4f;s.playSpatial(1,pos)}
            }
            return
        }
        s.playSpatial(when(id){62->4;61,63->1;else->2},pos)
    }

    fun update(
        t:Float,dt:Float,k:Float,cx:Float,floor:Float,cz:Float,h:Float,roomFloor:Float,
        palms:List<Vector3>,pinch:Vector3?,wandTip:Vector3?,wishCup:Vector3?,headLocal:Vector3?,
        scanning:Boolean,countdownRem:Float,
        propFit:PropFit,decor:RoomDecor?,previewSite:Boolean
    ){
        // Track newly unlocked World-in-Miniature chapters for elastic pop-in animations
        val qm=s.questMask
        if(prevQuestMask>=0 && qm!=prevQuestMask){
            if((prevQuestMask and 1)==0 && (qm and 1)!=0)chapterHearthT=t
            if((prevQuestMask and 2)==0 && (qm and 2)!=0)chapterGiftT=t
            if((prevQuestMask and 4)==0 && (qm and 4)!=0)chapterLightT=t
        }
        prevQuestMask=qm

        val open=s.expanded
        guide.update(!s.cleanMode && !Desk.visible && s.guideStep>=4 && introPhase==IntroPhase.DONE && !playing(t) && !s.north.finale && !letterVisible && !s.night.finale)
        postTrain.enabled=s.loadedMail && s.seal.isNotEmpty() && !wishFlying && !s.hasChapter(16)
        if(!rewardSent && t>=finaleUntil-3f){
            rewardSent=true
            if(!s.cleanMode)s.deliveryReply(starWorld)
        }
        if(open!=lastOpen){
            lastOpen=open
            since=t;kind=60
            from=s.rigPos+Vector3(0f,.2f,0f)
        }

        // 0) 3-Second Pure Filming Star Countdown
        if(introPhase==IntroPhase.COUNTDOWN){
            val activeCount=ceil(countdownRem.toDouble()).toInt().coerceIn(0,3)
            val pulseFrac=countdownRem%1f
            countdownStars.forEachIndexed { i,st->
                val showStar=i<activeCount && countdownRem>0f
                if(st.selfEnabled!=showStar)st.enabled=showStar
                if(showStar){
                    val span=(activeCount-1)*.11f
                    val sx=(i*.22f)-span
                    st.move(sx,-.02f,-.82f).size((.65f+.28f*sin(pulseFrac*PI.toFloat())))
                        .rotate(yaw=t*90f,roll=i*30f)
                }
            }
        }else{
            countdownStars.forEach { if(it.selfEnabled)it.enabled=false }
        }

        // 1) Unified Startup: SCAN_RADAR -> WAITING_WAND -> BLOOMING -> DONE
        if(introPhase==IntroPhase.SCAN_RADAR && !scanning){
            introPhase=IntroPhase.WAITING_WAND
            introStart=t
        }
        if(pinch!=null){
            if(introPhase==IntroPhase.WAITING_WAND)startBloom(t)
            else if(introPhase==IntroPhase.DONE)spell(65,t,pinch)
        }
        val age=t-since
        val finaleActive=t<finaleUntil
        val finalePulse=if(finaleActive) (.55f+.45f*sin(t*5.5f)) else 0f
        val pulse=max((1f-age/2f).coerceIn(0f,1f),finalePulse)

        val waitingWand=introPhase==IntroPhase.WAITING_WAND
        if(waitingWand){
            val fall=((t-introStart)/1.35f).coerceIn(0f,1f)
            val hover=Vector3(.05f*sin(t*1.2f),-.05f+.025f*sin(t*2.1f),-.72f)
            val anchor=wandTip?:hover
            val drop=(1f-fall)*(1f-fall)*.36f
            val fx=anchor.x;val fy=anchor.y+.026f+drop;val fz=anchor.z
            wandFlake.enabled=true;wandHalo.enabled=true
            wandFlake.move(fx,fy,fz).size(.85f+.12f*sin(t*4f)).rotate(yaw=t*55f,roll=sin(t*2.5f)*16f)
            wandHalo.move(fx,fy,fz).size(.85f+.28f*sin(t*5f))
            if(wandTip!=null){
                val prev=lastWandPos
                lastWandPos=wandTip
                if(prev!=null){
                    val d=sqrt((wandTip.x-prev.x).pow(2)+(wandTip.y-prev.y).pow(2)+(wandTip.z-prev.z).pow(2))
                    if(d in .004f..(.24f))wandTravel+=d
                }
                trailTimer+=dt
                if(trailTimer>=.04f){
                    trailTimer=0f
                    trailPos[trailHead]=Vector3(fx,fy,fz)
                    trailHead=(trailHead+1)%wandTrail.size
                }
                wandTrail.forEachIndexed { i,e->
                    val idx=(trailHead+i)%wandTrail.size
                    val frac=i.toFloat()/wandTrail.size
                    val tp=trailPos[idx]
                    e.enabled=wandTravel>.02f
                    if(e.selfEnabled)e.move(tp.x,tp.y-.01f*(1f-frac),tp.z).size(.18f+.38f*frac).rotate(roll=t*180f+i*30f)
                }
                if(wandTravel>=.28f)startBloom(t)
            }else{
                lastWandPos=null
                wandTrail.forEach { if(it.selfEnabled)it.enabled=false }
            }
        }else{
            if(wandFlake.selfEnabled)wandFlake.enabled=false
            if(wandHalo.selfEnabled)wandHalo.enabled=false
            wandTrail.forEach { if(it.selfEnabled)it.enabled=false }
        }

        val blooming=introPhase==IntroPhase.BLOOMING
        val b=if(blooming) t-introBloomStart else 100f
        if(blooming && b>=6.0f){
            introPhase=IntroPhase.DONE
            s.onIntroDone()
        }
        if(blooming && b>=2.95f && !introChimeStar){
            introChimeStar=true;s.play(4)
        }
        val snowGrow=if(blooming) (b/1.8f).coerceIn(0f,1f).let{1f-(1f-it).pow(3)} else 1f
        val treeGrow=if(blooming) easeOutBack((b-1.2f)/1.5f) else 1f
        val garlandGrow=if(blooming) ((b-2.2f)/.85f).coerceIn(0f,1f) else 1f
        val starGrow=if(blooming) easeOutBack((b-2.9f)/.65f) else 1f
        val deerGrow=if(blooming) easeOutBack((b-3.2f)/.8f) else 1f
        val bunnyGrow=if(blooming) easeOutBack((b-3.6f)/.75f) else 1f

        val show=k>.035f
        if(garden.selfEnabled!=show)garden.enabled=show
        val scale=max(.01f,k)*h
        garden.move(cx,floor,cz).size(scale)
        val (sxMat,szMat)=safeMat(s.compact)
        val growth=max(.01f,snowGrow)
        drift.pose.setScaleVector(Vector3(sxMat*growth,growth,szMat*growth))
        fir.enabled=treeGrow>.01f
        firShadow.enabled=fir.selfEnabled
        if(firShadow.selfEnabled)firShadow.size(1.38f*min(1f,treeGrow))
        fir.move(0f,FIR_Y,FIR_Z).rotate(yaw=if(blooming)(1f-min(1f,treeGrow))*160f else 0f)
        val breath=(1f+pulse*.026f*sin(age*7))*max(.01f,treeGrow)
        fir.pose.setScaleVector(Vector3(.85f*breath,breath,.85f*breath))

        // Chapter 1: Warm Hearth manifests when unlocked by feeding/patting Bell!
        realHouse.enabled=s.hasChapter(4) && !blooming
        val hearthUnlocked=s.hasChapter(1)
        val hearthGrow=if(!hearthUnlocked) 0f else if(chapterHearthT>0f) easeOutBack((t-chapterHearthT)/.85f) else if(blooming) easeOutBack((b-2.9f)/.85f) else 1f
        val hearthShow=propFit.hearth && hearthGrow>.01f
        if(hearth.selfEnabled!=hearthShow)hearth.enabled=hearthShow
        if(hearthShadow.selfEnabled!=hearthShow)hearthShadow.enabled=hearthShow
        if(hearthShow){
            hearth.size(.73f*hearthGrow)
            hearthShadow.size(1.12f*min(1f,hearthGrow))
            val boost=if(kind==66 || finaleActive) pulse else 0f
            flames.forEachIndexed {i,e->e.size(1.05f+.19f*sin(t*9+i*2)+boost*.32f).rotate(roll=sin(t*7+i)*9)}
            warmth.size(3.55f+.3f*sin(t*9)+boost*2)
            socks.rotate(roll=sin(age*9)*boost*2)
        }

        val starLit=if(s.north.hunting || s.north.joining) .0f else if(s.hasChapter(16)) 1.32f else .78f
        star.enabled=starGrow>.01f && starLit>0f;glow.enabled=star.selfEnabled
        star.size(max(.01f,starGrow*starLit)).rotate(roll=sin(t*1.3f)*8+360f*pulse*pulse)
        glow.size((3.2f+.7f*sin(t*2)+pulse*3.2f+s.music.tuneLight*1.6f)*max(.01f,starGrow)*starLit)
        lamps.forEachIndexed {i,e->
            val layer=i%8
            val lit=!blooming || b>=1.6f+layer*.15f
            if(e.selfEnabled!=lit)e.enabled=lit
            if(lit){
                val pop=if(blooming) easeOutBack((b-(1.6f+layer*.15f))/.35f) else 1f
                val music=if(i%2==0)s.music.bassLight else s.music.tuneLight
                e.size((.75f+.42f*sin(t*3+i*2.6f)+pulse+music*.85f)*max(.01f,pop))
            }
        }
        garland.enabled=garlandGrow>.01f
        garland.move(0f,.35f,0f).size(.82f*max(.01f,garlandGrow)).rotate(roll=sin(t*.7f)*1.3f)
        if(s.compact){
            val a=.82f*max(.01f,garlandGrow)
            garland.pose.setScaleVector(Vector3(a*.68f,a,a*.78f))
        }
        snowStars.forEachIndexed {i,e->
            val a=t*.9f+i*2.4f
            val v=(i*.381f+t*.21f)%1
            val radius=(.82f-.42f*v)*(if(blooming) (2.2f-1.2f*min(1f,b/2.4f)) else 1f)
            e.move(radius*cos(a),v*2.19f,.04f+radius*sin(a))
                .size(.45f+1.1f*sin(v*3.14f)).rotate(roll=a*80)
        }

        val hop=max(
            if(kind==61 || kind==64 || finaleActive)sin(min(1f,age/2)*PI.toFloat()) else 0f,
            if(t<bunnyJoyUntil)abs(sin((bunnyJoyUntil-t)*5f)) else 0f
        )
        bunny.enabled=bunnyGrow>.01f
        bunnyShadow.enabled=bunny.selfEnabled
        if(bunny.selfEnabled){
            val bxLocal=.998f-.038f*hop
            val bzLocal=.25f+hop*.09f
            val jumpH=.48f*abs(sin(4.71f*hop))*hop
            bunny.move(bxLocal-.12f,.026f+jumpH,bzLocal)
                .rotate(yaw=-26f+sin(t*2)*9f,roll=sin(t*3)*3f).size((1.18f+.03f*sin(t*3))*bunnyGrow)
            bunnyShadow.move(bxLocal-.12f,.003f,bzLocal).size(.52f*min(1f,bunnyGrow)*(1f-jumpH*.45f).coerceAtLeast(.4f))
        }

        // Chapter 2: Winter Gifts manifest when unlocked by Snowman interaction / wave / snowball!
        val giftsUnlocked=s.hasChapter(2)
        boxes.forEachIndexed {i,e->
            val spot=propFit.gifts.getOrNull(i)
            val giftDelay=i*.24f
            val giftGrow=when{
                !giftsUnlocked -> 0f
                chapterGiftT>0f -> easeOutBack((t-chapterGiftT-giftDelay)/.55f)
                blooming -> easeOutBack((b-(4.1f+giftDelay))/.55f)
                else -> 1f
            }
            val visible=spot!=null && giftGrow>.01f
            boxSnow[i].enabled=visible
            if(e.selfEnabled!=visible)e.enabled=visible
            if(boxShadows[i].selfEnabled!=visible)boxShadows[i].enabled=visible
            if(visible){
                val (gx,gz)=spot!!
                if((blooming || chapterGiftT>0f) && i>=introChimeGifts && giftGrow>.15f){
                    introChimeGifts=i+1;s.play(0,1f+i*.05f)
                }
                val allBounce=if(kind==64)max(0f,sin((age-i*.12f).coerceIn(0f,.54f)*5.82f)) else 0f
                val soloAge=t-giftPopTime[i]
                val soloBounce=if(soloAge in 0f..(.75f)) sin(soloAge/.75f*PI.toFloat())*1.25f else 0f
                val bounce=max(allBounce,soloBounce)
                e.move(gx,.112f+bounce*.39f,gz).size((.86f+i*.025f)*giftGrow*(1f+soloBounce*.14f))
                    .rotate(yaw=24f+i*43f+bounce*140+(1f-min(1f,giftGrow))*90f)
                boxSnow[i].move(gx,.014f,gz).size(.214f*min(1f,giftGrow))
                boxShadows[i].move(gx,.036f,gz).size(.44f*min(1f,giftGrow)*(1f-bounce*.28f).coerceAtLeast(.45f))
            }
        }

        val feedPalm=bell.update(t,dt,k,cx,floor,cz,h,palms,wandTip,headLocal,
            introPhase==IntroPhase.DONE && !letterVisible && !s.spells.writing && !Desk.visible && !s.night.active,
            deerGrow,finaleActive,age,if(kind==62)pulse else 0f)
        // Cupped palms Wish Orb -> Robin carries golden light to ignite the North Star & 20s Grand Finale
        if(!wishFlying && introPhase==IntroPhase.DONE && s.readyForWish && !finaleActive){
            val dispatch=hold.sample(wishCup!=null,s.paired,s.releasing,dt)
            wishCharge=hold.amount
            if(wishCup!=null){
                wishOrigin=Vector3(wishCup.x,wishCup.y+.03f,wishCup.z)

                wishOrb.enabled=true;wishCore.enabled=true
                wishOrb.move(wishOrigin.x,wishOrigin.y,wishOrigin.z).size(.45f+wishCharge*.9f+.15f*sin(t*8f))
                wishCore.move(wishOrigin.x,wishOrigin.y,wishOrigin.z).size(.28f+wishCharge*.45f).rotate(roll=t*190f)
                
            }else if(dispatch){
                wishFlying=true;wishFlightT=0f;wishCharge=0f;s.playSpatial(8,wishOrigin)
            }else if(wishCharge==0f){
                wishCharge=0f
                if(wishOrb.selfEnabled)wishOrb.enabled=false
                if(wishCore.selfEnabled)wishCore.enabled=false
            }
        }
        else if(!wishFlying){
            hold.clear();wishCharge=0f
            wishOrb.enabled=false;wishCore.enabled=false
        }
        // The star is on the fir's yaw axis. Its own spin never moves its centre.
        starWorld=if(show)Vector3(cx,floor+scale*(FIR_Y+STAR_Y*breath),cz+scale*FIR_Z)
            else s.rigPos+Vector3(0f,.28f,0f)
        var wishTarget:Vector3?=null
        if(wishFlying){
            wishFlightT+=dt/1.65f
            val u=wishFlightT.coerceIn(0f,1f)
            val arc=sin(u*PI.toFloat())*.38f
            val wx=wishOrigin.x+(starWorld.x-wishOrigin.x)*u
            val wy=wishOrigin.y+(starWorld.y-wishOrigin.y)*u+arc
            val wz=wishOrigin.z+(starWorld.z-wishOrigin.z)*u
            wishTarget=Vector3(wx,wy,wz)
            wishOrb.enabled=true;wishCore.enabled=true
            wishOrb.move(wx,wy,wz).size(1.1f+.35f*sin(t*12f))
            wishCore.move(wx,wy,wz).size(.6f).rotate(roll=t*280f)
            if(wishFlightT>=1f){
                wishFlying=false;wishCharge=0f
                wishOrb.enabled=false;wishCore.enabled=false
                finaleUntil=t+20f;rewardSent=false;finaleBeat=-1
                s.unlockChapter(16,starWorld)
                if(!s.w.aurora)s.toggleAuroraNight()
                spell(60,t,starWorld);s.playSpatial(4,starWorld);s.playSpatial(1,starWorld)
            }
        }

        if(finaleActive){
            val elapsed=20f-(finaleUntil-t)
            val beat=(elapsed/.75f).toInt()
            if(beat!=finaleBeat && elapsed<16f){
                finaleBeat=beat
                val id=targets.getOrNull(beat%max(1,targets.size))
                if(id!=null && elapsed in 3f..10f){
                    if(id<79)wallPulse[id-75]=t else lanternPulse[id-79]=t
                    s.playSpatial(4,roomLights[id-75])
                }else if(beat%2==0){
                    s.play(8,floatArrayOf(.84f,1f,1.12f,1.26f)[beat/2%4])
                }
            }
            if(elapsed in 3f..10f && targets.isNotEmpty()){
                val id=targets[min(targets.lastIndex,((elapsed-3f)/7f*targets.size).toInt())]
                val node=if(id<79)wallMounts[id-75] else lanterns[id-79]
                wishTarget=node.convertPositionTo(Vector3(0f,.14f,.14f),s.root)
            }else if(elapsed in 10f..15f)wishTarget=starWorld
        }
        val mark=wishTarget?:if(s.hasChapter(16) && show)starWorld else null
        stamp.enabled=mark!=null && !s.north.hunting && !s.north.joining && s.seal.isNotEmpty()
        if(mark!=null)stamp.move(mark.x,mark.y,mark.z+if(wishFlying).04f else .12f*h).size(if(wishFlying).68f else 1.15f*h)
        val hand=if(open && s.mailed && !(s.north.hunting && s.north.step==PolarStep.ROBIN))null else palms.firstOrNull { it!==feedPalm }
        val arrival=hand!=null && !wishFlying
        if(arrival && !perched && t>1f)spell(63,t,hand)
        perched=arrival
        val fly=if(s.evening.resting)s.evening.fly else if(kind==63 || kind==62 || kind==60 || wishFlying || finaleActive)max(pulse,if(wishFlying)1f else 0f) else 0f
        val a=t*1.4f*direction+fly*5
        val rigP=s.rigPos
        val rest=Vector3(rigP.x+.23f,rigP.y+.074f,rigP.z+.012f)
        val tx=wishTarget?.x ?: hand?.x ?: ((1-k)*rest.x+k*(cx+.84f*h)+fly*.47f*cos(a))
        val ty=wishTarget?.y ?: hand?.y?.plus(.036f) ?: ((1-k)*rest.y+k*(floor+1.46f*h)+fly*.51f+.035f*sin(a*3))
        val tz=wishTarget?.z ?: hand?.z ?: ((1-k)*rest.z+k*(cz+.22f*h)+fly*.31f*sin(a))
        val speed=min(1f,dt*if(arrival || wishFlying)11f else 5f)
        bx+=(tx-bx)*speed;by+=(ty-by)*speed;bz+=(tz-bz)*speed
        bird.enabled=!letterVisible
        bird.move(bx,by,bz).size(if(arrival)1.05f else 1.15f*(1-k)+k*2.72f*h).rotate(yaw=-21f+sin(t)*16)
        val flap=sin(t*23)*(if(arrival)6f else 32f+fly*30f)
        l.rotate(roll=-flap);r.rotate(roll=flap)

        // Physical 3D Snowball Parabolic Flight & Room Collisions
        val held=s.holdingSnow
        if(ballActive){
            ballAge+=dt
            val prevPos=ballPos
            ballVel=Vector3(ballVel.x,ballVel.y-4.8f*dt,ballVel.z)
            ballPos=Vector3(prevPos.x+ballVel.x*dt,prevPos.y+ballVel.y*dt,prevPos.z+ballVel.z*dt)
            flyingBall.enabled=true
            flyingBall.move(ballPos.x,ballPos.y,ballPos.z).size(1f).rotate(pitch=t*360f,roll=t*240f)
            var hit=false
            // 1. Hit Snowman -> unlocks Chapter 2 Gifts + joyful bounce!
            if(show && snowman.selfEnabled && snowmanHit(
                    Vertex(prevPos.x,prevPos.y,prevPos.z),Vertex(ballPos.x,ballPos.y,ballPos.z),
                    Vertex(snowmanWorldPos.x,snowmanWorldPos.y,snowmanWorldPos.z),h*k)){
                hit=true;snowmanPulse=t
                s.completeSnow(snowmanWorldPos)
                s.playSpatial(1,snowmanWorldPos)
                since=t;kind=61;from=ballPos
            }
            // 2. Hit Christmas Tree -> golden needle burst!
            if(!hit && show && hypot(ballPos.x-cx,ballPos.z-cz)<.52f*h && ballPos.y in floor..(floor+2.05f*h)){
                hit=true;spell(60,t,ballPos)
            }
            // 3. Hit Scanned Real Wall -> snow decal flush on wall normal!
            if(!hit && decor!=null){
                for(ws in decor.walls){
                    val planeDist=(ballPos.x-ws.x)*ws.nx+(ballPos.z-ws.z)*ws.nz
                    if(planeDist<=.04f && (prevPos.x-ws.x)*ws.nx+(prevPos.z-ws.z)*ws.nz>.04f && abs(ballPos.y-roomFloor-ws.y)<.32f && hypot(ballPos.x-ws.x,ballPos.z-ws.z)<.32f){
                        hit=true
                        splatTime=t;splatPos=Vector3(ballPos.x+ws.nx*(.02f-planeDist),ballPos.y,ballPos.z+ws.nz*(.02f-planeDist))
                        splatYaw=ws.yaw;splatPitch=0f
                        s.playSpatial(5,splatPos);since=t;kind=65;from=splatPos
                        break
                    }
                }
            }
            // 4. Hit Floor or max range -> snow decal flat on floor!
            if(!hit && (ballPos.y<=floor+.045f || ballAge>2.2f)){
                hit=true
                if(ballPos.y<=floor+.12f && abs(ballPos.x-cx)<1.38f*h && abs(ballPos.z-cz)<.85f*h){
                    splatTime=t;splatPos=Vector3(ballPos.x,floor+.012f,ballPos.z)
                    splatYaw=t*90f;splatPitch=90f
                    s.playSpatial(5,splatPos);since=t;kind=65;from=splatPos
                }
            }
            if(hit){ ballActive=false;flyingBall.enabled=false }
        }else if(held!=null && open && introPhase==IntroPhase.DONE){
            flyingBall.enabled=true;flyingBall.move(held.x,held.y,held.z).size(.9f)
        }else if(flyingBall.selfEnabled){
            flyingBall.enabled=false
        }
        val splatAge=t-splatTime
        val splatOn=splatAge in 0f..4.0f
        if(snowSplat.selfEnabled!=splatOn)snowSplat.enabled=splatOn
        if(splatOn){
            val melt=(1f-splatAge/4.0f).coerceIn(0f,1f)
            snowSplat.move(splatPos.x,splatPos.y,splatPos.z).size(1.35f*melt)
                .rotate(pitch=splatPitch,yaw=splatYaw)
        }

        // 3D Flying Parchment Stocking Letter update
        if(letterVisible){
            val la=((t-letterSpawnT)/.68f).coerceIn(0f,1f)
            val ease=1f-(1f-la).pow(3)
            val arc=sin(la*PI.toFloat())*.22f
            val lx=letterFrom.x+(letterTarget.x-letterFrom.x)*ease
            val ly=letterFrom.y+(letterTarget.y-letterFrom.y)*ease+arc+.012f*sin(t*2.4f)
            val lz=letterFrom.z+(letterTarget.z-letterFrom.z)*ease
            letterGroup.enabled=true
            letterGroup.move(lx,ly,lz).size(max(.005f,.84f*easeOutBack(la*1.15f)))
                .rotate(yaw=letterTargetYaw+(1f-ease)*180f,pitch=-6f)
            // Auto-dismiss if user walks > 1.8m away
            if(la>=1f && headLocal!=null && hypot(headLocal.x-letterTarget.x,headLocal.z-letterTarget.z)>1.85f){
                s.closeStockingReply()
            }
        }

        val flight=t-start
        val heads=if(flight in 0f..1.03f)s.bells.map{it.convertPositionTo(Vector3.ZERO,s.root)} else null
        val finish=if(heads!=null)s.rigPos+Vector3(0f,.24f,0f) else Vector3.ZERO
        dust.forEachIndexed {i,e->
            if(introPhase==IntroPhase.SCAN_RADAR && s.floor.scanning){
                // Golden stardust radar wave sweeping across the real floor during 1.85s room scan
                val wave=((t*1.1f)+(i%4)*.25f)%1.8f
                val rad=.25f+wave*1.45f
                val ang=i*(2f*PI.toFloat()/dust.size)+t*.6f
                e.enabled=true
                e.move(cos(ang)*rad,roomFloor+.03f+.04f*sin(i+t*5f),sin(ang)*rad)
                    .size((1f-wave/1.8f)*.65f).rotate(roll=t*160f)
                return@forEachIndexed
            }
            if(blooming && b in 0f..2.6f){
                val v=((b-(i%11)*.08f)/1.65f).coerceIn(0f,1f)
                e.enabled=v>0f && v<1f
                if(e.selfEnabled){
                    val ang=i*2.399f+v*4.2f
                    val rad=(1f-v)*(1f-v)*(1.8f+(i%7)*.22f)+.15f*h
                    val startY=floor+.35f+((i%9)*.24f)
                    val endY=floor+(.25f+(i%8)*.21f)*h
                    val px=cx+cos(ang)*rad
                    val py=startY+(endY-startY)*v+sin(v*PI.toFloat())*.22f
                    val pz=min(-.26f,cz+sin(ang)*rad)
                    e.move(px,py,pz).size(sin(v*PI.toFloat())*(.55f+h*.65f)).rotate(roll=v*320f)
                }
                return@forEachIndexed
            }
            if(heads!=null){
                val head=heads[i%2]
                val v=((flight-i*.007f)/.72f).coerceIn(0f,1f)
                e.enabled=v>0f && v<1f
                val wave=sin(v*PI.toFloat())
                if(e.selfEnabled)e.move(head.x+(finish.x-head.x)*v+.025f*cos(i*2f)*wave,
                    head.y+(finish.y-head.y)*v+wave*(.13f+.034f*sin(i*8f)),
                    head.z+(finish.z-head.z)*v+.082f*wave).size(.2f+.57f*wave).rotate(roll=v*240)
                return@forEachIndexed
            }
            val u=(age*.65f-i%7*.03f).coerceIn(0f,1f)
            e.enabled=u>0f && u<1f
            if(e.selfEnabled){
                val angle=i*2.4f+u*direction*3
                val radius=(.25f+.09f*(i%9))*u*(.62f+k)
                e.move(from.x+radius*cos(angle),from.y+u*(.48f+i%8*.13f)-u*u*1.28f,
                    from.z+radius*sin(angle)).size(sin(u*3.14f)*(.75f+k)).rotate(roll=u*220)
            }
        }

        val gustAge=t-gustTime
        val gustOn=gustAge in 0f..2.3f
        gustFlakes.forEachIndexed {i,f->
            val u=(gustAge-(i%9)*.035f)/1.85f
            val on=gustOn && u>0f && u<1f
            if(f.selfEnabled!=on)f.enabled=on
            if(on){
                val sw=i*2.1f+u*(5.5f+gustPower*2.5f)
                val spread=(.07f+.26f*u)*(0.7f+gustPower*.6f)
                val vx=gustVel.x.coerceIn(-1.6f,1.6f)
                val vy=gustVel.y.coerceIn(-.6f,1.1f)
                val vz=gustVel.z.coerceIn(-1.4f,.5f)
                val fx=gustOrigin.x+vx*u*.58f+cos(sw)*spread
                val fy=max(if(show)floor+.03f else -1.35f,gustOrigin.y+vy*u*.42f+.14f*u-u*u*.46f+sin(sw*.7f)*.06f)
                val fz=gustOrigin.z+vz*u*.55f+sin(sw)*spread
                f.move(fx,fy,fz).size(sin(u*PI.toFloat())*(.55f+i%4*.22f)*(.75f+.45f*gustPower))
            }
        }
        val wind=if(gustOn)gustVel.x.coerceIn(-1.5f,1.5f)*(1f-gustAge/2.3f)*.35f else 0f
        val activeSnow=if(s.evening.budget || !s.evening.snow)s.evening.flakeCount else if(finaleActive && t>finaleUntil-4f)20 else if(blooming) (6+(74*((b-.2f)/4.2f).coerceIn(0f,1f))).toInt() else s.evening.flakeCount
        if(show)snowfall.forEachIndexed{i,f->
            val on=i<activeSnow
            if(f.selfEnabled!=on)f.enabled=on
            if(on){
                val sx=(sin(i*2.4f)*2.02f+.08f*sin(i+t)+wind).coerceIn(-2.08f,2.08f)
                val sz=(.04f+cos(i*1.25f)*1.08f).coerceIn(-1.1f,1.14f)
                f.move(sx*sxMat,2.55f*(1-(i*.618f+t*(.08f+i%7*.007f))%1),sz*szMat).size(.7f+i%4*.27f)
            }
        }

        val snowHand=if(introPhase==IntroPhase.DONE && s.w.snow) (palms.firstOrNull() ?: wandTip) else null
        handFlakes.forEachIndexed { i,f->
            if(snowHand==null){
                if(f.selfEnabled)f.enabled=false
            }else{
                val cycle=((t+i*1.07f)%3.2f)/3.2f
                val settle=(cycle/.45f).coerceIn(0f,1f)
                val melt=if(cycle>.72f) 1f-(cycle-.72f)/.28f else 1f
                val ox=(i-1)*.032f
                val oz=((i%2)-.5f)*.025f
                val drop=(1f-settle)*(1f-settle)*.14f
                f.enabled=melt>.02f
                if(f.selfEnabled)f.move(snowHand.x+ox,snowHand.y+.016f+drop,snowHand.z+oz)
                    .size(.42f*min(1f,settle*2.2f)*melt).rotate(yaw=t*45f+i*60f)
            }
        }

        val caneAge=t-caneTime
        val caneOn=caneAge in 0f..2.2f
        if(giftCane.selfEnabled!=caneOn)giftCane.enabled=caneOn
        if(caneOn){
            val u=caneAge/2.2f
            val lift=sin(min(1f,u*1.3f)*PI.toFloat())*(.32f*max(.45f,h))
            val sc=easeOutBack(u*3.5f)*min(1f,(1f-u)*4f)*max(.55f,h*1.1f)
            giftCane.move(caneOrigin.x,caneOrigin.y+lift,caneOrigin.z)
                .size(max(.01f,sc)).rotate(yaw=u*420f,roll=sin(u*10f)*14f)
        }

        // 360-degree MR room wonderland: STRICT verified anchors when scanned == true!
        val roomShow=k>.08f
        if(roomWrap.selfEnabled!=roomShow)roomWrap.enabled=roomShow
        if(roomShow){
            val ceilH=decor?.ceiling ?: 2.55f
            val ceilY=floor+2.48f*h
            val lightUnlocked=s.hasChapter(4) && !letterVisible && s.evening.mood!=LightScene.DAY
            val ceilGrow=when{
                !lightUnlocked -> 0f
                chapterLightT>0f -> easeOutBack((t-chapterLightT)/1.0f)
                blooming -> easeOutBack((b-2.6f)/1.1f)
                else -> 1f
            }
            val wallGrow=if(blooming) easeOutBack((b-3.2f)/1.0f) else 1f
            val furnGrow=if(blooming) easeOutBack((b-3.8f)/1.0f) else 1f
            val auroraBoost=if(s.w.aurora || finaleActive) 1.65f else 1f

            // 1) Ceiling crystal star pendants (Chapter 3 reward!)
            ceilingPendants.forEachIndexed { i,e->
                val ang=i*(2f*PI.toFloat()/ceilingPendants.size)+.28f
                val rad=(if(i%2==0) 1.15f else 1.37f)*h
                val drop=.02f+(i%3)*.12f
                val sc=k*max(.01f,ceilGrow)*(.85f+(i%3)*.12f)
                e.enabled=ceilGrow>.01f && (!s.evening.budget || i%2==0)
                if(e.selfEnabled){
                    e.move(cx+cos(ang)*rad,ceilY-drop*h,cz+sin(ang)*rad*.55f)
                        .size(sc*h).rotate(yaw=t*18f+i*45f,roll=sin(t*1.3f+i)*5.5f)
                }
            }
            // 2) Overhead aurora / starlight canopy
            auroraCanopy.forEachIndexed { i,e->
                val ang=i*.314f+t*(if(s.w.aurora || finaleActive) .28f else .08f)
                val rad=(.84f+(i%5)*.14f)*h
                val wave=sin(t*1.8f+i*.7f)*.12f
                e.enabled=ceilGrow>.01f && (!s.evening.budget || i%2==0)
                if(e.selfEnabled){
                    e.move(cx+cos(ang)*rad,ceilY+(-.18f+wave)*h,cz+sin(ang)*rad*.55f)
                        .size(h*k*max(.01f,ceilGrow)*(.55f+.35f*sin(t*2.6f+i))*auroraBoost)
                }
            }
            // 3) Wall wreaths & Nordic star lamps: ONLY verified walls when scanned!
            val wallList=decor?.walls.orEmpty()
            wallMounts.forEachIndexed { i,w->
                val spot=wallList.getOrNull(i)
                val visible=spot!=null && wallGrow>.01f
                if(w.selfEnabled!=visible)w.enabled=visible
                if(visible){
                    val ws=spot!!
                    val pAge=t-wallPulse[i]
                    val wp=if(pAge in 0f..1.4f) sin(pAge/1.4f*PI.toFloat()) else if(finaleActive) .4f else 0f
                    val sc=k*max(.01f,wallGrow)*(1f+wp*.18f)
                    placeLight(i,ws.x,roomFloor+ws.y,ws.z)
                    w.move(ws.x,roomFloor+ws.y,ws.z).size(sc)
                        .rotate(yaw=ws.yaw,roll=sin(t*1.2f+i)*2f+wp*18f)
                    wallGlows[i].size((1.5f+.45f*sin(t*2.4f+i)+wp*2.2f)*auroraBoost)
                }
            }
            // 4) Bedside / furniture lanterns: ONLY verified furniture when scanned (or safe tree-flank fallback if 0 furniture)
            val furnList=decor?.furniture.orEmpty().filter{hypot(it.x-cx,it.z-cz)>2.4f*h+.22f}
            lanterns.forEachIndexed { i,l->
                val spot=furnList.getOrNull(i) ?: if(i==0 && wallList.size<2) EdgeSpot(cx-.64f*h,floor-roomFloor,cz-.51f*h,28f) else if(i==1 && wallList.isEmpty()) EdgeSpot(cx+.64f*h,floor-roomFloor,cz-.51f*h,-28f) else null
                val visible=spot!=null && furnGrow>.01f
                if(l.selfEnabled!=visible)l.enabled=visible
                if(lanternShadows[i].selfEnabled!=visible)lanternShadows[i].enabled=visible
                if(visible){
                    val fs=spot!!
                    val pAge=t-lanternPulse[i]
                    val lp=if(pAge in 0f..1.6f) sin(pAge/1.6f*PI.toFloat()) else if(finaleActive) .5f else 0f
                    val sc=k*max(.01f,furnGrow)*(1f+lp*.12f)*(if(i>=furnList.size)h else 1f)
                    placeLight(4+i,fs.x,roomFloor+fs.y,fs.z)
                    l.move(fs.x,roomFloor+fs.y,fs.z).size(sc).rotate(yaw=fs.yaw+sin(t+i)*3f)
                    lanternShadows[i].move(fs.x,roomFloor+fs.y+.003f,fs.z).size(.36f*min(1f,sc))
                    val music=if(i==0)s.music.bassLight else s.music.tuneLight
                    lanternGlows[i].size(1.9f+.35f*sin(t*5f+i)+lp*2.4f+music*1.3f)
                }
            }
            // Playful Snowman: sits on 3rd verified furniture spot, or inside verified clear floor footprint when scanned!
            val snowSpot=EdgeSpot(cx+(if(s.compact)1.30f else 1.18f)*h,floor-roomFloor,cz-.17f*h,-28f)
            val sAge=t-snowmanPulse
            val sp=max(if(sAge in 0f..1.2f) abs(sin(sAge*6.5f))*(1f-sAge/1.2f) else 0f,
                if(finaleActive) .35f*abs(sin(t*6f)) else 0f)
            snowman.enabled=furnGrow>.01f
            manSnow.enabled=snowman.selfEnabled
            snowmanShadow.enabled=snowman.selfEnabled
            if(snowman.selfEnabled){
                snowmanWorldPos=Vector3(snowSpot.x,roomFloor+snowSpot.y+sp*.22f*h,snowSpot.z)
                val smScale=k*max(.01f,furnGrow)*h
                snowman.move(snowSpot.x,snowmanWorldPos.y,snowSpot.z)
                    .size(smScale).rotate(yaw=snowSpot.yaw+sin(t*1.6f)*8f,roll=sin(t*2.2f)*4f+sp*16f)
                manSnow.move(snowSpot.x,roomFloor+snowSpot.y,snowSpot.z).size(.236f*smScale)
                snowmanShadow.move(snowSpot.x,roomFloor+snowSpot.y+.03f*smScale,snowSpot.z)
                    .size(.52f*smScale*(1f-sp*.4f).coerceAtLeast(.4f))
            }
            // 5) 360-degree full-room ambient snowfall
            surroundSnow.forEachIndexed { i,f->
                val on=(!s.evening.budget || i<12) && !s.floating && !s.compact && s.w.snow && s.spells.snowPower<=0f && (!blooming || b>=.8f+i*.08f)
                if(f.selfEnabled!=on)f.enabled=on
                if(on){
                    val ang=i*2.399f+t*.14f+wind*.25f
                    val rad=1.05f+(i%7)*.22f
                    val fall=1f-((i*.618f+t*(.065f+(i%5)*.008f))%1f)
                    f.move(cos(ang)*rad,roomFloor+.08f+fall*(ceilH-.14f),sin(ang)*rad)
                        .size(k*(.62f+(i%4)*.2f))
                }
            }
        }

        val storm=s.spells.snowPower
        val stormOn=storm>0 && !letterVisible
        if(stormGroup.selfEnabled!=stormOn)stormGroup.enabled=stormOn
        if(stormOn)stormFlakes.forEachIndexed { i,f->
            f.enabled=!s.evening.budget || i<36
            if(!f.selfEnabled)return@forEachIndexed
            val angle=2.4f*i+t*.18f+storm*2.4f
            val d=.65f+(i%13)*.118f
            val u=(i*.618f+t*(.17f+.014f*(i%7)))%1f
            val py=roomFloor+(1-u)*(decor?.ceiling?:2.62f)
            f.move(d*cos(angle),py,d*sin(angle)).rotate(roll=i*5f+t*68f)
                .size((.67f+.17f*(i%6))*(storm*4f).coerceAtMost(1f)*sin(u*3.14159f))
        }
        s.north.update(dt,k,h,starWorld,snowman,bird,palms,wishCup,introPhase==IntroPhase.DONE && !playing(t) && !letterVisible,s.trainAngle)
        pocket.enabled=!s.night.active && !s.north.hunting && !s.north.finale && s.mailed && open && k>.86f && introPhase==IntroPhase.DONE && !s.cleanMode && !finaleActive
        if(pocket.selfEnabled)pocketFrame(t,dt,cx,cz,palms) else palmTime=0f
        val showMarks=(previewSite && k<.05f) || (introPhase==IntroPhase.SCAN_RADAR && s.floor.scanning)
        landingMarks.forEachIndexed {i,e->
            if(e.selfEnabled!=showMarks)e.enabled=showMarks
            if(showMarks){
                val ang=i*(2f*PI.toFloat()/landingMarks.size)+t*(if(introPhase==IntroPhase.SCAN_RADAR) 1.4f else .35f)
                val rx=if(introPhase==IntroPhase.SCAN_RADAR) (.6f+((t*1.2f)%1.4f)) else 2.13f*h*sxMat
                val rz=if(introPhase==IntroPhase.SCAN_RADAR) rx else 1.13f*h*szMat
                val ox=if(introPhase==IntroPhase.SCAN_RADAR) 0f else cx
                val oz=if(introPhase==IntroPhase.SCAN_RADAR) 0f else cz
                e.move(ox+cos(ang)*rx,floor+.025f+.012f*sin(t*3f+i),oz+sin(ang)*rz)
                    .size(.42f+.12f*sin(t*4f+i)).rotate(roll=t*60f)
            }
        }
    }
}
