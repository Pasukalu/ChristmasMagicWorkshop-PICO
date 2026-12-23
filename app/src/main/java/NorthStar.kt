package studio.northwindow.workshop.content

import androidx.compose.runtime.*
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.math.Vector3
import kotlin.math.*

/** Stage projection, effects and per-slot persistence for "The missing North Star". */
internal class NorthStar(private val s:Studio){
    private val key get()="north.${s.slot}"
    private fun read()=PolarJourney(s.prefs.getString(key,null))
    private var path=read()
    var step by mutableStateOf(path.step)
        private set
    var cleared by mutableStateOf(s.prefs.getBoolean("$key.cleared",false))
        private set
    private var paused by mutableStateOf(false)
    private var endingAt=-100f
    private var lastBeat=-1
    private var transition=-50f
    private var start=Vector3.ZERO
    private var beaconPoint=Vector3.ZERO
    private var pendingReply=false
    private var available=false
    private val stage=s.group()
    private val art=s.art
    private val piece=art.model("starshard",stage)
    private val hint=art.model("spark",stage,"halo",BlendingMode.ADD)
    private val ice=art.model("glacier",stage,mat=art.material(blend=BlendingMode.FADE,unique="glacier").apply{setOpacity(.77f)})
    private val arch=s.group(s.world).rotate(yaw=42f)
    private val tunnel=art.model("polargate",arch).move(0f,.012f,.254f).size(.44f)
    private val puzzle=s.group(stage)
    private val shards=List(5){i->art.model("starshard",puzzle).rotate(roll=i*72f)}
    private val starGlow=art.model("spark",puzzle,"halo",BlendingMode.ADD).move(0f,0f,-.015f)
    private var railway:SkyRail?=null
    private val aurora=List(2){i->
        art.model("borealis",s.story,mat=art.material(blend=BlendingMode.FADE,unique="northern$i")
            .apply{setOpacity(if(i==0).82f else .53f)}).also{it.enabled=false}
    }
    private val skyTrain=s.group(stage)
    private val cars=List(4){ i->
        val m=art.model(if(i==0)"engine" else "mailcoach",skyTrain)
        if(i==0)repeat(3){art.model("drivers",m).move(-.116f+.069f*it,.033f,0f)}
        art.model("spark",m,"halo",BlendingMode.ADD).move(0f,.17f,.05f).size(1.42f)
        m
    }
    private val sparks=List(44){art.model("glitter",skyTrain)}
    private val hit=s.group(stage)
    private val glowPoint=Vector3(-.357f,.025f,-.95f)
    val enabled get()=s.hasChapter(16) && !s.preview && !paused && !s.evening.resting
    val hunting get()=enabled && step in PolarStep.HAT..PolarStep.JOIN
    val finale get()=enabled && s.t-endingAt in 0f..16f
    val joining get()=finale && s.t-endingAt<2.30f
    val express get()=hunting && path.armed
    val clue get()=when{
        !s.expanded && step==PolarStep.HOME->"北极星已归位  ·  点此展开雪村"
        !s.expanded && step==PolarStep.INVITE->"展开雪村  ·  铃铛有新来信"
        !s.expanded->"展开雪村，跟着碎片的光走"
        path.armed->"已鸣笛  ·  等列车穿过拱门"
        step==PolarStep.ICE && path.warmth>0->"正在融冰  ·  ${(path.warmth*3f).toInt()} / 3  ·  继续捧暖"
        else->step.clue
    }
    init{
        s.hit(hit,110,.14f,.14f,.115f)
        s.hit(s.group(tunnel).move(0f,.24f,0f),111,.31f,.53f,.42f)
        s.hit(puzzle,112,.265f,.265f,.075f)
        s.hit(s.group(ice).move(0f,.1f,0f),113,.3f,.3f,.3f)
        hide()
    }
    private fun hide(){
        stage.enabled=false;tunnel.enabled=false;available=false
        path.cancelMotion()
    }
    fun reload(){
        path=read();step=path.step;paused=false
        cleared=s.prefs.getBoolean("$key.cleared",false)
        endingAt=-100f;transition=-50f;pendingReply=false;lastBeat=-1
        hide()
    }
    fun pause(){
        if(!hunting)return
        paused=true;hide()
    }
    fun begin(replay:Boolean=false){
        if(!s.hasChapter(16) || s.preview || s.waitPermission || s.floor.scanning)return
        s.night.pause()
        s.spells.writing=false;s.setClean(false);s.closeStockingReply()
        paused=false
        if(!s.expanded)s.act(10)
        if(replay && step==PolarStep.HOME){
            path=PolarJourney(null);step=path.step
        }
        if(step==PolarStep.INVITE){
            path.touch(PolarStep.INVITE,s.t);commit(false)
            s.readStory(NORTH_INVITATION)
        }else if(step==PolarStep.HOME)s.readStory(NORTH_REPLY)
    }
    fun replayEnding(){
        if(!cleared || s.preview || !s.hasChapter(16) || step!=PolarStep.HOME)return
        s.night.pause()
        s.closeStockingReply();s.setClean(false);paused=false;s.spells.writing=false
        if(!s.expanded)s.act(10)
        celebrate()
    }
    private fun celebrate(){
        endingAt=s.t;lastBeat=-1;pendingReply=true
        railway=null
        s.play(8);s.evening.light(LightScene.AURORA);s.music.celebrate()
    }
    private fun commit(animate:Boolean=true){
        if(s.preview)return
        step=path.step
        val edit=s.prefs.edit().putString(key,step.name)
        if(step==PolarStep.HOME){
            cleared=true;edit.putBoolean("$key.cleared",true)
            celebrate()
        }else if(animate){
            start=beaconPoint;transition=s.t
            s.playSpatial(8,start,.03f)
        }
        edit.apply()
    }
    fun assist(){
        if(!s.expanded){s.act(10);return}
        if(!hunting){begin();return}
        collect(step)
    }
    fun collect(target:PolarStep){
        if(!available || !hunting || target!=step || s.spells.writing || s.stockingReply!=null)return
        val warmth=path.warmth
        val armed=path.armed
        if(path.touch(target,s.t))commit()
        else if(warmth!=path.warmth || armed!=path.armed)s.play(4,.82f+path.warmth*.4f)
    }
    fun handle(id:Int):Boolean{
        if(!hunting || !available || s.spells.writing)return false
        val target=when(id){
            81->PolarStep.HAT
            63->PolarStep.ROBIN
            113->PolarStep.ICE
            111->PolarStep.TRAIN
            62,108->PolarStep.BELL
            60,112->PolarStep.JOIN
            110->step
            else->return false
        }
        if(id==112 && step!=PolarStep.JOIN)return true
        if(target!=step)return false
        if(target==PolarStep.BELL)s.bell.pet(s.t)
        collect(target)
        return true
    }
    private fun mix(a:Vector3,b:Vector3,u:Float,arc:Float=0f)=Vector3(
        a.x+(b.x-a.x)*u,a.y+(b.y-a.y)*u+arc*sin(PI.toFloat()*u),a.z+(b.z-a.z)*u)
    fun update(dt:Float,k:Float,h:Float,star:Vector3,man:Entity,bird:Entity,
               palms:List<Vector3>,cup:Vector3?,canPlay:Boolean,angle:Float){
        val t=s.t
        aurora.forEachIndexed { i,e->
            val northern=if(s.night.finale)s.night.game.choice==NightWish.COURAGE else s.w.aurora
            val visible=k>.65f && (finale || (northern && !hunting)) && canPlay
            if(e.selfEnabled!=visible)e.enabled=visible
            if(visible){
                val r=(if(finale)1.52f else 1.22f)+i*.26f
                val y=(star.y+.14f).coerceIn(.21f,.52f)
                e.move(star.x,y+.055f*sin(t*.61f+i*2f)+.12f*i,-.24f)
                    .rotate(yaw=17f*sin(t*.18f+i*3f),roll=3f*sin(t*.37f+i))
                e.pose.setScaleVector(Vector3(r,if(finale).88f else .54f,r))
            }
        }
        if(pendingReply && t-endingAt>=14.8f){
            pendingReply=false
            if(enabled && !s.cleanMode && !Desk.visible)s.readStory(NORTH_REPLY,star)
        }
        if(!enabled || (!hunting && !finale) || !s.expanded || k<.80f || !canPlay){
            hide()
            return
        }
        stage.enabled=true
        available=!Desk.visible && !s.cleanMode && !s.spells.writing && s.stockingReply==null
        if(!available)path.cancelMotion()
        else if(hunting && path.frame(t,dt,palms.isNotEmpty(),cup!=null,s.paired,s.releasing,trainAtGate(angle-42f)))commit()

        val elapsed=t-endingAt
        val assembling=step==PolarStep.JOIN
        val endPoint=if(assembling)cup?.let{s.nearHead(it+Vector3(0f,.112f,0f),.44f)}
            ?:Vector3(0f,.013f,-.77f) else glowPoint
        val destination=if(finale)mix(Vector3(0f,.013f,-.77f),star,(elapsed/2.4f).coerceIn(0f,1f),.22f) else endPoint
        puzzle.enabled=step.count>0 && (!finale || elapsed<2.6f)
        puzzle.move(destination.x,destination.y,destination.z)
        val spread=when{
            finale->.043f*(1f-elapsed*1.5f).coerceIn(0f,1f)
            assembling->.035f+.006f*sin(t*3)
            else->.009f
        }
        val radius=if(assembling || finale).107f else .071f
        for((i,e) in shards.withIndex()){
            val a=i*2*PI.toFloat()/5
            val arrival=if(i==step.count-1 && !finale)((t-transition)/.83f).coerceIn(0f,1f) else 1f
            e.enabled=i<step.count
            if(e.selfEnabled){
                val from=start-destination
                val p=mix(from,Vector3(-spread*sin(a),spread*cos(a),0f),arrival,.15f)
                e.move(p.x,p.y,p.z).size(radius).rotate(roll=i*72f+180f*(1f-arrival))
            }
        }
        starGlow.size(if(assembling || finale)2.55f else 1.25f)
        tunnel.enabled=step==PolarStep.TRAIN
        ice.enabled=step==PolarStep.ICE
        val icePos=Vector3(.244f,.017f,-.91f)
        if(ice.selfEnabled)ice.move(icePos.x,icePos.y,icePos.z)
            .size(.63f*(1f-.54f*path.warmth)).rotate(yaw=t*17f)
        beaconPoint=when(step){
            PolarStep.HAT->man.convertPositionTo(Vector3(0f,.68f,.05f),s.root)
            PolarStep.ROBIN->bird.convertPositionTo(Vector3(.078f,.045f,.014f),s.root)
            PolarStep.ICE->icePos+Vector3(0f,.072f,.024f)
            PolarStep.TRAIN->tunnel.convertPositionTo(Vector3(0f,.58f,0f),s.root)
            PolarStep.BELL->s.deer.convertPositionTo(Vector3(0f,.215f,.19f),s.root)
            else->star
        }
        val marker=hunting && !assembling
        piece.enabled=marker;hint.enabled=marker;hit.enabled=marker
        if(marker){
            val p=beaconPoint
            val sz=if(step==PolarStep.ICE).067f else (.22f*h).coerceIn(.042f,.096f)
            val y=p.y+.012f*sin(t*3f)
            piece.move(p.x,y-sz*.35f,p.z).rotate(roll=12*sin(t*2f)).size(sz)
            hint.move(p.x,y,p.z-.013f).size((1.13f+.27f*sin(4*t))*sz*21)
            hit.move(p.x,y,p.z)
        }
        skyTrain.enabled=finale && elapsed>2.3f
        if(!skyTrain.selfEnabled)return
        val beat=(elapsed/.82f).toInt()
        if(lastBeat!=beat){
            lastBeat=beat
            if(beat in 3..15)s.playSpatial(4,star)
            if(beat==4)s.spells.cast(Spell.COMET,star,false)
        }
        val rail=railway?:run{
            val from=s.engine.convertPositionTo(Vector3.ZERO,s.root)
            SkyRail(Vertex(from.x,from.y,from.z),Vertex(star.x,star.y,star.z),h).also{railway=it}
        }
        for((i,e) in cars.withIndex()){
            val pose=rail.pose((elapsed-2.4f)/11.6f,i)
            e.enabled=pose!=null
            if(pose!=null)e.move(pose.p.x,pose.p.y,pose.p.z).size(pose.size)
                .rotate(yaw=pose.yaw,roll=pose.roll)
        }
        sparks.forEachIndexed {i,e->
            val u=((elapsed-2.35f-i*.06f)/8.6f).coerceIn(0f,1f)
            val a=i*2.4f+u*6.28f
            val r=sin(u*PI.toFloat())
            e.enabled=u>0 && u<1
            if(e.selfEnabled)e.move(star.x+r*cos(a)*(.52f+h),star.y+.36f*r-r*u*.75f,
                min(-.38f,star.z+r*sin(a)*.43f)).size(.93f*r).rotate(roll=t*90+i*15f)
        }
    }
}
