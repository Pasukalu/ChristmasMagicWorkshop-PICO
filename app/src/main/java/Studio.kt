package studio.northwindow.workshop.content

import android.content.Context
import android.media.SoundPool
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pico.spatial.core.container.SpatialViewContent
import com.pico.spatial.core.ecs.*
import com.pico.spatial.core.ecs.resource.*
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.core.math.Color4
import com.pico.spatial.tracking.hmd.HMDTrackingProvider
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.gesture.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlin.math.*

@Composable
fun HomeStage(){
    val ctx=LocalContext.current
    val head=remember { HMDTrackingProvider() }
    var shop by remember { mutableStateOf<Studio?>(null) }
    val life=LocalLifecycleOwner.current.lifecycle
    DisposableEffect(head){
        head.start()
        val listener=LifecycleEventObserver { _,e ->
            if(e==Lifecycle.Event.ON_PAUSE) shop?.focusApp(false)
            if(e==Lifecycle.Event.ON_RESUME) shop?.focusApp(true)
        }
        life.addObserver(listener)
        onDispose { life.removeObserver(listener);shop?.close();head.stop() }
    }
    LaunchedEffect(shop){
        val s=shop?:return@LaunchedEffect
        var last=withFrameNanos { it }
        while(isActive) withFrameNanos { s.frame(((it-last)*1e-9f).coerceIn(0f,.06f)); last=it }
    }
    SpatialView(Modifier.pointerInput(ctx){
        detectSpatialTapGesture(ctx){ shop?.tap(it.targetEntity) }
    }.pointerInput(ctx){
        detectSpatialDragGesture(ctx,onDragStart={_,v->shop?.start(v.targetEntity)},
            onDragEnd={shop?.end(true)},onDragCancel={shop?.end(false)}){v->
            val d=v.dragAmount
            shop?.drag(d.x,d.y,d.z)
        }
    },initial={content,_->
        val art=RailAssets(ctx)
        val labels=listOf(10,11,21,22).flatMap { listOf("b${it}_0","b${it}_1") }
        art.prepare("sundial moon wisp mailcoach glacier starshard polargate borealis station snowtable festivepine railpiece redscarf polarbow wintercrown carrot snowbank biscuit icing drift stockings fireplace flame0 flame1 flame2 fir bunny northstar merry glitter robin robinwing0 robinwing1 house0 spruce decgift engine drivers lamp plaque garland glints globedome spark bellbody bellhoof bellhead belleyes jingle base pad select flake ribbon button order note starcookie wandflake candycane wreath lantern snowman icicle wallstar shadow letter3d snowball".split(" "),labels+"halo")
        art.prepare("winterclock minutearm clockbase chime_pine chime_home chime_star wishlantern noel sleigh stag boot310 helper frost baker cab310 ruby310 ice310 sun310 star310 veil310 outskirts".split(" "),emptyList())
        art.retainPrints(labels)
        withTimeoutOrNull(1800){head.dataFlow.first { it.hmdPose.position.y in .4f..2.6f }}
        shop=Studio(ctx,art,content,head).also { it.focusApp(life.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    })
}

internal class Studio(val ctx:Context,val art:RailAssets,val content:SpatialViewContent,val head:HMDTrackingProvider){
    val prefs=ctx.getSharedPreferences("globes",0)
    private fun prior(i:Int)=prefs.getString("postball$i",null)?:prefs.getString("ball$i",null)
    var slot by mutableIntStateOf(prefs.getInt("current",0).coerceIn(0,2))
    var w=Workshop.read(prior(slot))
    val undo=ArrayDeque<String>()
    var preview by mutableStateOf(false)
    var mailed by mutableStateOf(prefs.getBoolean("mailed$slot",false))
    var loadedMail by mutableStateOf(prefs.getBoolean("cargo$slot",false))
    private fun readSeal():Ink {
        val old=prefs.getString("seal.$slot",null)
        val mark=sealedInk(mailed,old,prefs.getString("charm.$slot.0",null)) ?: return emptyList()
        if(old!=mark)prefs.edit().putString("seal.$slot",mark).apply()
        return decodeInk(mark)
    }
    var seal=readSeal()
        private set
    private fun loadAlbum()=SealAlbum(prefs.getString("album.$slot",null))
    var album=loadAlbum()
        private set
    private fun rememberSeal(){
        if(!hasChapter(16) || preview || seal.isEmpty())return
        val old=album.pack()
        album.record(seal)
        val saved=album.pack()
        if(old!=saved)prefs.edit().putString("album.$slot",saved).apply()
    }
    fun archivedReply(stamp:Ink){
        if(preview || stamp.isEmpty())return
        val text="那天你寄来的信，我一直收着。你看，火漆上还是你亲手画的样子。愿这点星光，也能照亮今天的你。"
        storyLetter=true;stockingReply=text;replyCard.print(text,true,stamp)
        showpiece.spawnLetter3d(t,rigPos)
    }
    val readyForWish get()=canWish(questMask,mailed) && expanded && !hasChapter(16)
    val route=MailRoute()
    var routeProgress by mutableIntStateOf(0)
    var targetCount by mutableIntStateOf(2)
    fun resetRoute(){route.reset();routeProgress=0}
    fun ring(index:Int,p:Vector3){
        playSpatial(4,p)
        if(!mailed || !hasChapter(2) || hasChapter(4))return
        if(index!=route.step){play(3);return}
        if(route.ring(index,targetCount))unlockChapter(4,p)
        routeProgress=route.step
    }
    fun completeSnow(pos:Vector3){
        if(north.hunting){north.collect(PolarStep.HAT);return}
        if(!hasChapter(1) || !mailed)return
        unlockChapter(2,pos);onWaveSnow()
    }
    fun loadParcel(){
        if(!hasChapter(2) || !hasChapter(4) || !mailed || loadedMail)return
        loadedMail=true
        if(!preview)prefs.edit().putBoolean("cargo$slot",true).apply()
        play(8)
    }
    fun post(lines:Ink){
        if(preview || lines.isEmpty())return
        if(!hasChapter(1) || mailed){charms.save(0,lines);return}
        val frozen=encodeInk(lines)
        seal=decodeInk(frozen)
        if(seal.isEmpty())return
        prefs.edit().putBoolean("mailed$slot",true).putString("seal.$slot",frozen)
            .putString("charm.$slot.0",frozen).apply()
        mailed=true
        charms.refreshMail()
        play(2)
        if(!expanded)act(10)
    }
    val chapterTitle get()=when{
        night.available->night.title
        north.enabled->"消失的北极星  ·  ${north.step.count} / 5"
        else->"铃铛的最后一封信  ·  ${Integer.bitCount(questMask and 15)} / 4"
    }
    val instruction get()=when{
        spells.writing->"食指画圆或五角星  ·  点此收笔"
        preview->"正在预演  ·  轻点这里返回主线"
        !hasChapter(1)->"第一站  ·  摊手喂铃铛，或轻点小鹿"
        !mailed->"给姜饼画一笔  ·  轻点这里寄信"
        night.available->night.clue
        north.enabled->north.clue
        !expanded->"展开雪村  ·  继续送信"
        !hasChapter(2)->"捏起雪球再松手，或轻点雪人"
        !hasChapter(4)->"跟着金光点灯  ·  ${routeProgress+1} / $targetCount"
        !loadedMail->"把礼盒拖进掌中球，或点礼盒装车"
        !hasChapter(8)->"托起掌中球，或轻点底座发车"
        !hasChapter(16)->"双掌向上合捧再分开，或轻点树星"
        else->"已送达  ·  轻点这里拆开回信"
    }
    fun assist(){
        if(spells.writing){spells.writing=false;spells.cancelInput();return}
        when{
            preview->leavePreview()
            !hasChapter(1)->triggerDemoFeed()
            !mailed->Desk.open(this,true)
            night.available->night.assist()
            north.enabled->north.assist()
            !expanded->act(10)
            !hasChapter(2)->showpiece.spell(81,t)
            !hasChapter(4)->showpiece.tapLight(route.step,t)
            !loadedMail->loadParcel()
            !hasChapter(8)->act(30)
            !hasChapter(16)->showpiece.sendWish(t)
            else->openStockingReply()
        }
    }
    val sounds=SoundPool.Builder().setMaxStreams(10).build()
    val clips=listOf("choose","success","magic","mistake","bell_high","snow_whoosh","cookie_munch","fire_warm","chime_arp",
        "midnight_pine","midnight_home","midnight_star").map { name->
        ctx.assets.openFd("sound/$name.wav").use {sounds.load(it,1)}
    }
    val music=ListeningRoom(this)
    private fun audio(on:Boolean){music.focus(on && active)}
    val shadowTex:TextureResource = run {
        val sz=128
        val bmp=android.graphics.Bitmap.createBitmap(sz,sz,android.graphics.Bitmap.Config.ARGB_8888)
        for(y in 0 until sz)for(x in 0 until sz){
            val dx=(x-sz*.5f)/(sz*.5f);val dy=(y-sz*.5f)/(sz*.5f)
            val r2=dx*dx+dy*dy
            val a=if(r2>=1f) 0 else ((1f-r2)*(1f-r2)*142f).toInt().coerceIn(0,142)
            bmp.setPixel(x,y,(a shl 24) or 0x071019)
        }
        TextureResource.create(bmp).also { it.toGlobal() }
    }
    val shadowMat=art.material(blend=BlendingMode.FADE,unique="contact_shadow").apply {
        setBaseColorTexture(shadowTex)
    }
    val letterMat=art.material(unique="stocking_letter3d")
    private val replyCard=ReplyCard(this)
    fun close(){evening.close();village.close();showpiece.close();floor.close();Desk.detach(this);Guide.detach(this);hands.enable(false);room.close();script?.close();replyCard.close();shadowTex.close();music.close();sounds.release();art.close()}
    private val fx get()=music.effects*.22f*(if(evening.resting).31f else 1f)
    fun play(i:Int,rate:Float=1f){
        if(music.effects>0)sounds.play(clips[i],fx,fx,0,0,rate.coerceIn(.75f,1.35f))
    }
    fun playSpatial(i:Int,localPos:Vector3,jitter:Float=.05f){
        if(music.effects==0)return
        val pose=head.latestData?.hmdPose
        val j=1f+(((t*997f+i*37).toInt()%11-5)*.2f)*jitter
        if(pose==null){ play(i,j);return }
        val wp=Vector3(
            rootPos.x+localPos.x*rootCos+localPos.z*rootSin,
            rootPos.y+localPos.y,
            rootPos.z-localPos.x*rootSin+localPos.z*rootCos
        )
        val dx=wp.x-pose.position.x;val dy=wp.y-pose.position.y;val dz=wp.z-pose.position.z
        val dist=sqrt(dx*dx+dy*dy+dz*dz).coerceAtLeast(.15f)
        val atten=(1.65f/(1f+dist*.42f)).coerceIn(.20f,1f)
        val right=pose.rotation.rotateVector(Vector3(1f,0f,0f))
        val pan=((dx*right.x+dy*right.y+dz*right.z)/dist).coerceIn(-.85f,.85f)
        val lv=atten*(.74f-.38f*pan);val rv=atten*(.74f+.38f*pan)
        sounds.play(clips[i],lv*fx,rv*fx,0,0,j.coerceIn(.82f,1.22f))
    }
    val root=Entity().also { content.addEntity(it) }
    val story=Entity().also{root.addChild(it)}
    fun group(parent:Entity=story)=Entity().also {parent.addChild(it)}
    val rig=group()
    val world=group(rig).move(0f,0f,-.052f)
    val floor=Floor(ctx,root,art)
    var requestFloor=false
    val room=RoomMemory(ctx,root)
    private val spot get()=room.spots[slot]
    private val hands=Hands()
    var enabledHands by mutableStateOf(prefs.getBoolean("hands",ctx.authorized()))
        private set
    var handStatus by mutableStateOf("未开启")
        private set
    var sceneScale by mutableFloatStateOf(prefs.getFloat("sceneScale",1f).coerceIn(.6f,1f))
        private set
    var cleanMode by mutableStateOf(false)
        private set
    var questMask by mutableIntStateOf(prefs.getInt("mailQuest$slot",0))
        private set
    var countdownUntil by mutableFloatStateOf(-10f)
        private set
    private var lastCountTick=0
    var guideStep by mutableIntStateOf(if(prefs.getBoolean("guided",false))4 else 0)
        private set
    var stockingReply by mutableStateOf<String?>(null)
        private set
    private var replyIndex=0
    private val stockingReplies=listOf(
        "「铃铛」把你的心愿藏进了最亮的那根松针里，明天醒来就会发芽。",
        "平安夜特权生效：今晚不加班、不焦虑，烦恼全部交给壁炉化掉。",
        "知更鸟刚从北极星回来，说你今年已经很棒啦，记得抱抱自己。",
        "2026 的第一场雪，会替你把所有好消息一并送到门口。",
        "「铃铛」偷吃了一颗星星姜饼，偷偷在你的袜子里塞了一整袋好运。",
        "屋外的世界很大，但这一刻，整片北欧冬夜都在你的房间里为你亮着。",
        "别忘了给自己留一份圣诞礼物——哪怕只是一杯热可可和早点睡觉。",
        "愿望不需要很大声，雪花落进你掌心的时候，圣诞老人就已经听见了。",
        "今年所有的奔波都在今晚靠站，下一程小火车只开往开心和松弛。",
        "雪兔在树下数了三遍：你的幸运额度已经蓄满，随时可以拆封！",
        "如果今晚抬头看树顶的北极星，它眨眼那一下，就是在回应你。",
        "愿你新的一年：房间常暖、心愿常亮，所有相遇都像今晚一样温柔。"
    )
    var trainAngle=0f
        private set
    private var lastBaseTap=-10f
    private var previewUntil=-1f
    private var lastSite:Site?=null
    private var palmHoldMix=0f
    private var palmHoldPos=Vector3.ZERO
    fun setClean(on:Boolean){ cleanMode=on }
    fun hasChapter(bit:Int)=(questMask and bit)!=0
    private fun syncGlobeFromQuest(){
        w.cells.fill(null)
        w.place(0,Piece.TREE)
        if(hasChapter(1))w.place(1,Piece.HOUSE)
        if(hasChapter(2)){w.place(2,Piece.GIFT);w.place(6,Piece.GIFT)}
        if(hasChapter(4)){w.place(3,Piece.LIGHT);w.place(4,Piece.LIGHT)}
        if(hasChapter(8)){w.place(5,Piece.TRAIN);w.awakened=true} else w.awakened=false
        if(preview){w.snow=true;w.aurora=true}else evening.sync()
    }
    fun unlockChapter(bit:Int,pos:Vector3?=null){
        if((questMask and bit)!=0 || preview)return
        if(bit==16 && !readyForWish)return
        if(bit==8 && (!loadedMail || !mailed || questMask and 7!=7))return
        questMask = questMask or bit
        prefs.edit().putInt("mailQuest$slot",questMask).apply()
        syncGlobeFromQuest()
        if(bit==16){rememberSeal();evening.light(LightScene.AURORA);music.celebrate()}
        refresh()
        if(pos!=null)playSpatial(8,pos) else play(8)
    }
    private fun stopSession(){
        night.pause();music.endConcert()
        end(false);village.leave();hands.suspendInput();showpiece.resetSession();spells.reload()
        closeStockingReply();countdownUntil=-10f;lastCountTick=0
        replyIndex=0;lastBaseTap=-10f;cleanMode=false;palmHoldMix=0f;expanded=false
        resetRoute();undo.clear();draft=null
    }
    fun unlockAllSandbox(){
        if(preview)return
        stopSession();preview=true;questMask=31;mailed=true;loadedMail=true
        syncGlobeFromQuest();w.music=2;audio(true);refresh();act(10);play(8)
    }
    fun leavePreview(){if(preview)restoreSlot(slot)}
    fun resetQuest(){
        stopSession();preview=false;questMask=0;loadedMail=false;mailed=false
        prefs.edit().putInt("mailQuest$slot",0).remove("mailed$slot").remove("cargo$slot").remove("seal.$slot").apply()
        seal=emptyList();charms.refreshMail();north.reload();night.reload()
        evening.reload();music.reset();syncGlobeFromQuest();refresh();replayIntro()
    }
    private fun restoreSlot(index:Int){
        stopSession();preview=false;slot=index
        spells.reload();bell.reset();village.switch();north.reload();night.reload()
        w=Workshop.read(prior(slot))
        questMask=prefs.getInt("mailQuest$slot",0)
        mailed=prefs.getBoolean("mailed$slot",false)
        loadedMail=prefs.getBoolean("cargo$slot",false)
        seal=readSeal();album=loadAlbum();rememberSeal();evening.reload();music.reset()
        syncGlobeFromQuest();printPlaque();audio(true);refresh();play(0)
    }
    fun switchSlot(){restoreSlot((slot+1)%3)}
    fun startFilmingCountdown(){
        cleanMode=true
        closeStockingReply()
        if(expanded)expanded=false
        showpiece.prepareCountdown()
        countdownUntil=t+3.05f
        lastCountTick=4
        play(0)
    }
    fun scaleScene(v:Float){
        sceneScale=v.coerceIn(.6f,1f)
        prefs.edit().putFloat("sceneScale",sceneScale).apply()
    }
    fun advanceGuide(target:Int){
        if(guideStep>=target)return
        guideStep=target
        if(guideStep>=4){
            prefs.edit().putBoolean("guided",true).apply()
            Guide.close(this)
        }
    }
    fun skipGuide(){ showpiece.skipIntro();advanceGuide(4) }
    fun restartGuide(){
        stopSession();guideStep=0;showpiece.restartScan()
        prefs.edit().putBoolean("guided",false).apply()
        Guide.open(this)
    }
    fun onWaveSnow(){}
    fun onFeedComplete(){unlockChapter(1);if(guideStep>=2)advanceGuide(4)}
    fun onIntroDone(){if(guideStep<4)advanceGuide(if(hasChapter(1))4 else 3)}
    fun replayIntro(){ countdownUntil=-10f;closeStockingReply();showpiece.startIntro(t) }
    fun triggerWandBloom(){ if(!floor.scanning && !waitPermission)showpiece.startBloom(t) }
    fun triggerDemoSnow(){
        val p=rig.convertPositionTo(Vector3(0f,.2f,.15f),root)
        showpiece.snowGust(p,Vector3(.9f,.45f,-.35f),.85f,t)
        completeSnow(p)
    }
    fun triggerDemoFeed(){ showpiece.feedJoy(t) }
    var storyLetter=false
        private set
    fun readStory(text:String,source:Vector3?=null){
        storyLetter=true;stockingReply=text
        replyCard.print(text,true)
        showpiece.spawnLetter3d(t,source?:deer.convertPositionTo(Vector3(0f,.32f,.02f),root))
    }
    fun openStockingReply(originPos:Vector3?=null){
        storyLetter=false
        val next=if(hasChapter(16) && replyIndex==0)"你的信到了！我把你画的那一笔盖在了火漆上。今晚最亮的星星，归你啦。" else stockingReplies[replyIndex % stockingReplies.size]
        replyIndex++
        stockingReply=next
        replyCard.print(next)
        showpiece.spawnLetter3d(t,originPos)
    }
    fun deliveryReply(p:Vector3){replyIndex=0;openStockingReply(p)}
    fun closeStockingReply(){
        stockingReply=null;storyLetter=false
        showpiece.hideLetter3d()
    }
    fun toggleAuroraNight(){
        evening.light(if(w.aurora)LightScene.EVE else LightScene.AURORA)
        showpiece.spell(60,t)
        play(4)
    }
    private var nextPermission=0f
    private var active=true
    private val home=Vector3(0f,-.31f,-1.32f)
    private var draft:Vector3?=null
    private val resting get()=draft?:spot.local()?:home
    private var origin=home
    private var dz=0f
    private val inkMat=art.material(unique="paper")
    private val plaque=art.model("plaque",rig,mat=inkMat).move(0f,.113f,-.01f)
    private var script:TextureResource?=null
    private val controls=mutableListOf<Entity>()
    private val padFaces=mutableListOf<Entity>()
    private val bulbs=List(8){ i->
        val a=3.30f+i*.399f
        art.model("spark",world,"halo",BlendingMode.ADD).move(.289f*cos(a),.142f+.024f*cos(a*8),.289f*sin(a))
    }
    fun setHands(on:Boolean){
        enabledHands=on
        prefs.edit().putBoolean("hands",on).apply()
        nextPermission=0f
        if(!on)hands.enable(false)
    }
    fun focusApp(on:Boolean){
        active=on
        if(!on){village.ride?.running=false;hands.enable(false);end(false);spells.cancelInput()}
        nextPermission=0f
        audio(on)
    }
    private fun handFrame(dt:Float){
        if(t>=nextPermission){
            if(requestFloor && floor.authorized()){requestFloor=false;waitPermission=false;floor.scan()}
            val granted=enabledHands && ctx.authorized()
            hands.enable(active && granted && !evening.resting)
            handStatus=when{
                !enabledHands->"未开启"
                !granted->"等待系统授权"
                hands.tracking->"已识别双手"
                hands.available->"请举起双手"
                else->hands.fallback?:"等待手势，可点按"
            }
            nextPermission=t+.6f
        }
        if(!active || !enabledHands || evening.resting || north.finale || Desk.visible || (dragging>=0 && dragging!=30) || stockingReply!=null || floor.scanning || waitPermission || guideStep==0){ hands.suspendInput();if(dragging<0)village.cancel();return }
        val before=hands.spread.engaged
        val commit=hands.frame(expanded,dt,village.active)
        if(night.active){hands.spread.reset();return}
        if(village.active){
            village.dualPinch(hands.spread.engaged,hands.spread.fraction,commit!=null)
            if(hands.spread.engaged || before)suppress=t+.35f
            return
        }
        if(hands.spread.engaged && !before){end(false);play(0)}
        if(hands.spread.engaged || before)suppress=t+.35f
        if(commit!=null && commit!=expanded)act(10)
    }
    val bell get()=showpiece.bell
    val charms get()=showpiece.charms
    fun readInk()=decodeInk(prefs.getString("ink$slot","").orEmpty())
    fun saveInk(value:Ink){
        if(preview)return
        prefs.edit().putString("ink$slot",encodeInk(value)).apply()
        printPlaque();say(15);play(2)
    }
    private fun printPlaque(){
        charms.reload()
        val lines=readInk()
        plaque.enabled=lines.isNotEmpty()
        if(lines.isEmpty())return
        val paper=android.graphics.Bitmap.createBitmap(1024,224,android.graphics.Bitmap.Config.ARGB_8888)
        val canvas=android.graphics.Canvas(paper)
        canvas.drawColor(0xffffefd0.toInt())
        val brush=android.graphics.Paint(1).apply{
            color=0xffb97c31.toInt();strokeWidth=7f
            style=android.graphics.Paint.Style.STROKE
        }
        canvas.drawRoundRect(10f,10f,1014f,214f,30f,30f,brush)
        brush.color=0xffe6bd73.toInt();brush.strokeWidth=2.5f
        canvas.drawRoundRect(20f,20f,1004f,204f,22f,22f,brush)
        // High-contrast warm ivory halo + bold burgundy ink for crisp mobile vertical video readability
        val glowBrush=android.graphics.Paint(1).apply{
            color=0xfffff9e8.toInt();strokeWidth=18f;strokeCap=android.graphics.Paint.Cap.ROUND
            style=android.graphics.Paint.Style.FILL
        }
        brush.apply{
            color=0xff681526.toInt();strokeWidth=11.5f;strokeCap=android.graphics.Paint.Cap.ROUND
            style=android.graphics.Paint.Style.FILL
        }
        for(pass in 0..1){
            val b=if(pass==0)glowBrush else brush
            val r=if(pass==0)8.5f else 5.5f
            for(line in lines)for((i,p) in line.withIndex()){
                val q=line[maxOf(0,i-1)]
                val x=36+952*p.x;val y=25+174*p.y
                if(i==0)canvas.drawCircle(x,y,r,b)
                else canvas.drawLine(36+952*q.x,25+174*q.y,x,y,b)
            }
        }
        val next=TextureResource.create(paper)
        next.toGlobal()
        inkMat.setBaseColorTexture(next)
        script?.close();script=next
    }
    private fun bounded(p:Vector3,x:Float,y:Float,z:Float)=Vector3(
        (p.x+x).coerceIn(-2.5f,2.5f),(p.y+y).coerceIn(-1.45f,.9f),(p.z+z).coerceIn(-3.8f,-.80f))
    fun nudge(x:Int,y:Int,z:Int){
        if(spot.busy)return
        expanded=false
        draft=bounded(resting,x*.08f,y*.08f,z*.08f)
        spot.preview()
        refresh()
    }
    fun pin(){
        if(spot.busy)return
        val point=resting
        draft=null;expanded=false
        spot.place(point);refresh()
    }
    fun recall(){
        if(spot.busy)return
        draft=null;expanded=false;spot.recall()
        floor.invalidate();align();refresh()
    }
    fun restore(){
        if(spot.busy || !spot.remembered)return
        draft=null;expanded=false;spot.restore();refresh()
    }
    fun forget(){
        if(spot.busy)return
        draft=null;spot.forget()
    }
    var rigPos=Vector3(0f,-.3f,-1.3f)
        private set
    private var rootPos=Vector3(0f,1.6f,0f)
    private var rootCos=1f
    private var rootSin=0f
    fun riderOrigin()=head.latestData?.hmdPose?.position?.takeIf{it.y in .4f..2.6f}?.let{toRootLocal(it)}?:Vector3(0f)
    private fun toRootLocal(stagePos:Vector3):Vector3 {
        val dx=stagePos.x-rootPos.x;val dy=stagePos.y-rootPos.y;val dz=stagePos.z-rootPos.z
        return Vector3(dx*rootCos-dz*rootSin,dy,dx*rootSin+dz*rootCos)
    }
    private fun align(){
        val pose=head.latestData?.hmdPose
        val pos=pose?.position?.takeIf {it.y in .4f..2.6f}?:Vector3(0f,1.6f,0f)
        val q=pose?.rotation
        val rad=if(q==null)0f else atan2(2f*(q.w*q.y+q.x*q.z),1-2f*(q.x*q.x+q.y*q.y))
        val yaw=rad*180/PI.toFloat()
        rootPos=pos;rootCos=cos(rad);rootSin=sin(rad)
        root.move(pos.x,pos.y,pos.z).rotate(yaw=yaw)
    }
    val actions=mutableMapOf<Entity,Int>()
    fun hit(e:Entity,id:Int,width:Float,height:Float,depth:Float=.024f){
        art.hit(e,width,height,depth,false)
        actions[e]=id
    }
    val board=art.material(unique="board")
    val note=art.material(unique="note")
    val buttons=List(19){art.material(unique="btn$it")}
    val deer=group().move(-.326f,-.154f,-1.10f).size(.405f).rotate(yaw=23f)
    val hoof=art.model("bellhoof",deer).move(-.098f,.136f,.078f)
    val face=art.model("bellhead",deer).move(0f,.326f,.03f)
    val bells=List(2){art.model("jingle",face).move(if(it==0)-.193f else .193f,.205f,-.022f)}
    val eyes=art.model("belleyes",face)
    val dome=art.model("globedome",world,mat=art.material("halo",BlendingMode.FADE,"glass").apply {
        setBaseColor(Color4(.8f,.94f,1f,.36f))
    }).size(5.8f).move(0f,-.4296f,0f)
    val glints=art.model("glints",world)
    val lights=art.model("ribbon",world)
    val flakes=List(88){art.model("flake",world)}
    val focus=art.model("select",world)
    val pads=List(7){i->
        val a=i*PI.toFloat()/3
        group(world).move(if(i==0)0f else .151f*cos(a),.014f,if(i==0)0f else .151f*sin(a))
    }
    val orbit=group(world)
    val engine=art.model("engine",orbit).move(0f,.013f,.254f).size(.44f)
    val kinds=listOf("house0","spruce","lamp","decgift","engine")
    fun miniature(parent:Entity,i:Int):Entity {
        val model=art.model(kinds[i],parent).size(listOf(.56f,.226f,.63f,.44f,.34f)[i])
        if(i==3)model.move(0f,.035f,0f)
        if(i==2)art.model("spark",model,"halo",BlendingMode.ADD).move(0f,.098f,.056f).size(1.4f)
        return model
    }
    val pieces=pads.map { p-> List(5){i->group(p).also {miniature(it,i)}} }
    private val cabinWindow=art.model("spark",pieces[1][0],"halo",BlendingMode.ADD).move(0f,.05f,.05f)
    val ghost=group()
    val previews=List(5){miniature(ghost,it)}
    var chosen=0
    var cell=-1
    var t=0f
    var magic=-10f
    private var dragShake=ShakeDetector()
    private var shook=false
    var expanded=false
    var zoom=0f
    var hauling=false;private set
    private var dropPos=Vector3.ZERO
    var waitPermission=false
    private var permissionClock=0f
    fun requestRoom(){
        requestFloor=true;waitPermission=true;permissionClock=t
    }
    val compact get()=floor.site?.compact?:true
    val floating get()=floor.site==null
    val paired get()=hands.paired && active && !Desk.visible && dragging<0
    val releasing get()=hands.release && active && !Desk.visible
    val holdingSnow get()=if(spells.writing || Desk.visible || dragging>=0)null else hands.holding?.let(::toRootLocal)
    fun nearHead(p:Vector3,limit:Float):Vector3{
        val h=head.latestData?.hmdPose?.position?.let(::toRootLocal)?:return p
        val v=p-h
        val d=sqrt(v.x*v.x+v.y*v.y+v.z*v.z)
        if(d>=limit || d<.001f)return p
        return h+Vector3(v.x*limit/d,v.y*limit/d,v.z*limit/d)
    }
    var hintUntil=0f
    var hint=0
    var lastNote=-1
    var dragging=-1
    var dx=0f
    var dy=0f
    var travel=0f
    var near=-1
    var suppress=-1f
    var gx=0f
    var gy=0f
    val evening=Evening(this)
    val north=NorthStar(this)
    val night=Midnight(this)
    val village=VillageEditor(this)
    val spells=RoomMagic(this)
    private val showpiece by lazy {Festival(this)}
    private val signs=group()
    private val trim=group(world)
    init {

        align()
        rememberSeal()
        room.restore()
        if(floor.mode==SurfaceMode.FLOAT)floor.setSurface(SurfaceMode.FLOAT) else if(floor.authorized())floor.scan()
        printPlaque()
        art.model("garland",trim)
        rig.move(0f,-.3f,-1.3f)
        art.model("base",world)
        hit(group(pieces[1][0]).move(0f,.06f,0f),107,.125f,.12f,.106f)
        hit(group(world).move(0f,-.047f,.21f),30,.48f,.105f,.2f)
        pads.forEach { padFaces.add(art.model("pad",it)) }
        repeat(3){art.model("drivers",engine).move(-.116f+.069f*it,.033f,0f)}
        art.model("bellbody",deer)
        art.model("order",signs,mat=board).move(0f,.438f,-1.33f)
        art.model("note",signs,mat=note).move(0f,.314f,-1.30f)
        buttons.forEachIndexed { i,mat->
            val x=when(i){in 0..5,17->-.478f;in 6..11,18->.478f;else->(i-14)*.175f}
            val y=if(i>=17).274f else if(i<12).18f-(i%6)*.091f else -.405f
            val button=art.model("button",story,mat=mat).move(x,y,if(i<12||i>=17)-1.13f else -.97f)
            controls.add(button);hit(button,i,.17f,.082f,.032f)
        }
        ghost.enabled=false
        syncGlobeFromQuest()
        refresh()
        if(guideStep<4)Guide.open(this)
        android.util.Log.i(TAG,"Workshop ready")
    }
    fun refresh(){

        buttons.forEachIndexed { i,m->
            if(i!=10 && i!=17 && i!=18)return@forEachIndexed
            val key=when(i){
                10->if(expanded)11 else 10
                11->if(w.order==6)13 else 12
                16->18+slot
                17,18->i+4
                in 12..15->i+2
                else->i
            }
            val on=when(i){10->expanded;17->plaque.selfEnabled;else->spot.remembered}
            art.ink(m,"b${key}_"+if(on)"1" else "0")
        }
        lights.enabled=w.aurora
        orbit.enabled=w.awakened && !north.finale && w.cells.any {it?.piece==Piece.TRAIN}
        pieces.forEachIndexed { i,row->
            val c=w.cells[i]
            row.forEachIndexed { k,e->
                e.enabled=c?.piece?.ordinal==k && !(k==4 && w.awakened)
                if(c!=null && e.selfEnabled)e.rotate(yaw=c.turns*45f).size(.8f+c.scale*.2f)
            }
        }
        if(!preview)prefs.edit().putString("postball$slot",w.pack()).putInt("current",slot).apply()
        updateNote()
    }
    fun updateNote(){}
    fun say(i:Int){hint=i;hintUntil=t+2.4f}
    fun act(id:Int){
        if(north.finale && id!=82)return
        if(night.handle(id))return
        if(north.handle(id))return
        if(id==108){bell.gift();return}
        if(id==107){spells.cast(Spell.LIGHT);return}
        if(id==99){assist();return}
        if(id in 100..105){showpiece.tapLight(id-100,t);return}
        if(id==106){if(hasChapter(4) && !loadedMail)loadParcel() else act(30);return}
        if(id==30 && cleanMode && showpiece.introPhase!=IntroPhase.WAITING_WAND){
            if(t-lastBaseTap<.5f){cleanMode=false;lastBaseTap=-10f;play(0)} else lastBaseTap=t
            return
        }
        if((floor.scanning || waitPermission || guideStep==0) && id in listOf(10,30,62))return
        if(showpiece.introPhase==IntroPhase.WAITING_WAND && (id==10 || id==30 || id==62)){
            showpiece.startBloom(t);return
        }
        if(id==62 && !expanded){if(!hasChapter(1))triggerDemoFeed() else bell.pet(t);return}
        if((id==10 || id==62) && expanded)showpiece.cancel()
        if(id in 60..85){showpiece.spell(id,t);return}
        if(expanded && id !in listOf(8,10,15,17,18,30,9))return
        val before=w.pack()
        var sound=0
        when(id){
            in 0..5 -> {chosen=id;cell=-1;say(0)}
            in 40..46 -> return
            6->w.snow=!w.snow
            7->w.aurora=!w.aurora
            8->{music.toggle();return}
            9,30->{
                magic=t;unlockChapter(8,resting);sound=2
            }
            10->{expanded=!expanded;magic=t;sound=2;}
            11->if(w.deliver()){
                sound=1;magic=t;undo.clear();cell=-1;chosen=-1
                say(if(w.order==6)12 else 11)
            }else if(w.order<6){say(3);sound=3}
            12,13->if(cell>=0 && w.cells[cell]!=null)w.adjust(cell,id==13) else say(10)
            14->if(undo.isNotEmpty()){w=Workshop.read(undo.removeLast());audio(true);cell=-1}
            15->{w.inscription=(w.inscription+1)%4;say(4+w.inscription)}
            17,18->{Desk.open(this,id==17);return}
            16->{switchSlot();return}
            else->return
        }
        if(before!=w.pack() && id!=11 && id!=14 && id!=16)rememberEdit(before)
        if(w.ready())hintUntil=0f
        play(sound);refresh()
    }
    fun rememberEdit(s:String){if(undo.size>=32)undo.removeFirst();undo.addLast(s)}
    fun tap(e:Entity?){
        if(!active || Desk.visible || hands.spread.engaged || t<=suppress || dragging>=0)return
        val id=actions[e]?:return
        if(evening.resting){evening.tap(id);return}
        if(village.active){village.tap(id);return}
        if(storyLetter){closeStockingReply();suppress=t+.35f;return}
        if(stockingReply!=null && id!=82){closeStockingReply();return}
        act(id)
    }
    fun start(e:Entity?){
        if(evening.resting || north.finale || night.active)return
        val id=actions[e]?:-1
        if(village.active){
            if(active && !Desk.visible && !hands.spread.engaged && village.begin(id)){
                dragging=id;dx=0f;dy=0f;dz=0f
            }
            return
        }
        if(id<0 || !active || Desk.visible || stockingReply!=null || (preview && id in 90..94) || id in 40..46 || hands.spread.engaged || (expanded && id !in 90..94 && id !in 70..74 && id!=106))return
        if(id in 70..74){
            if(!hasChapter(4) || loadedMail)return
            hauling=true;dropPos=e!!.convertPositionTo(Vector3.ZERO,root);showpiece.carry(dropPos)
        }
        dragging=id
        if(id==106 || id==30){dragShake.reset();shook=false}
        if(id in 90..94)charms.begin(id-90)
        origin=resting;dz=0f
        dx=0f;dy=0f;travel=0f;near=-1
        val i=dragging
        val k=when(i){
            in 0..4->i
            in 40..46->w.cells[i-40]?.piece?.ordinal?:return
            else->return
        }
        val p=pads.getOrNull(i-40)?.convertPositionTo(Vector3.ZERO,root)
        gx=p?.x?:-.478f;gy=p?.y?:.18f-i*.091f
        previews.forEachIndexed { n,m->m.enabled=n==k }
        ghost.move(gx,gy,-1f);ghost.enabled=true
    }
    fun drag(x:Float,y:Float,z:Float){
        if(dragging<0)return
        val space=content.localSpatialCoordinateSpace
        val a=root.convertPositionFrom(content.convertPosition(Vector3.ZERO,ViewCoordinateSpace.Local,space),null)
        val b=root.convertPositionFrom(content.convertPosition(Vector3(x,y,z),ViewCoordinateSpace.Local,space),null)
        dx+=b.x-a.x;dy+=b.y-a.y;dz+=b.z-a.z;travel+=abs(b.x-a.x)
        if(village.active){village.drag(Vector3(dx,dy,dz));return}
        if(hauling)showpiece.carry(dropPos+Vector3(dx,dy,dz))
        if(dragging in 90..94)charms.drag(dragging-90,Vector3(dx,dy,dz))
        if(ghost.selfEnabled){
            ghost.move(gx+dx,gy+dy,-1f)
            var best=.155f
            near=-1
            pads.forEachIndexed { i,p->
                val q=p.convertPositionTo(Vector3.ZERO,root)
                val dist=hypot(gx+dx-q.x,gy+dy-q.y)
                if(dist<best){best=dist;near=i}
            }
        }
    }
    fun end(commit:Boolean){
        val id=dragging
        if(id<0)return
        if(village.active){village.finish(commit);dragging=-1;suppress=t+.18f;return}
        if(hauling){showpiece.drop(commit);hauling=false}
        if(id in 90..94)charms.end(id-90,commit)
        if(commit && !shook && id==30 && !spot.busy){
            if(travel-abs(dx)>.14f)spells.cast(Spell.SNOW,rigPos)
            else if(abs(dx)+abs(dy)+abs(dz)>.022f){
                draft=bounded(origin,dx,dy,dz);spot.preview();say(14)
            }
        }
        if(commit && ghost.selfEnabled && near>=0){
            if(id in 0..4){chosen=id;act(40+near)}
            else if(id in 40..46){
                rememberEdit(w.pack());w.swap(id-40,near);cell=near;refresh()
            }
        }
        dragging=-1;ghost.enabled=false;near=-1;suppress=t+.16f
    }
    private val cadence=AmbientClock()
    fun frame(frameTime:Float){
        if(!active)return
        val dt=cadence.accumulate(frameTime,evening.resting || (village.display && evening.lightMode))
        if(dt<=0f)return
        t+=dt;handFrame(dt);music.frame(dt)
        if(village.active){
            if(waitPermission && active && t-permissionClock>2f){waitPermission=false;requestFloor=false}
            val site=floor.site
            val y=if(site==null)-.35f else (floor.height?:0f)-rootPos.y
            village.render(t,dt,site?.x?:0f,y,site?.z?:-1.10f,(site?.scale?:.287f)*sceneScale)
            return
        }
        showpiece.tick(t);updateNote()
        if((dragging==30 || dragging==106) && !shook && dragShake.sample(dx,dt)){
            shook=true;spells.cast(Spell.SNOW,rigPos)
        }
        spells.frame(t)
        cabinWindow.enabled=spells.houseLit
        if(spells.houseLit)cabinWindow.size(.84f+.1f*sin(t*3f))
        val age=t-magic
        val burst=(1-age/1.8f).coerceIn(0f,1f)
        val goal=if(hands.spread.engaged)hands.spread.fraction else if(expanded)1f else 0f
        zoom+=(goal-zoom)*min(1f,dt*6)
        val offset=burst*.025f*sin(age*21)
        val baseRest=if(dragging==30)bounded(origin,dx,dy,dz) else resting
        if(waitPermission && active && t-permissionClock>2f){waitPermission=false;requestFloor=false;advanceGuide(1)}
        val site=floor.site
        if(site!=null && site!=lastSite){lastSite=site;previewUntil=t+5f}
        if(site==null)lastSite=null
        if(guideStep==0 && floor.scanned)advanceGuide(1)
        val countingDown=t<countdownUntil
        if(countingDown){
            val rem=ceil((countdownUntil-t).toDouble()).toInt().coerceIn(1,3)
            if(rem<lastCountTick){ lastCountTick=rem;play(0,1f+(3-rem)*.08f) }
        }else if(lastCountTick in 1..4){
            lastCountTick=0
            showpiece.startIntro(t)
        }
        val rootY=rootPos.y
        val estFloor=if(rootY in .75f..2.2f)-rootY else -1.15f
        val ground=if(site==null)-.435f else floor.height?.let { it-rootY } ?: estFloor
        val roomFloor=floor.floorHeight?.let { it-rootY } ?: estFloor
        val cx=site?.x?:0f
        val cz=site?.z?:-1.05f
        val h=(site?.scale?:.255f)*sceneScale
        val useHands=enabledHands && active && !Desk.visible && !hands.spread.engaged && dragging<0 && !night.active
        val palms=if(useHands && !spells.writing) listOfNotNull(hands.leftPalm,hands.rightPalm).map(::toRootLocal) else emptyList()
        val cast=if(useHands && !spells.writing)hands.cast?.let(::toRootLocal) else null
        val wandTip=if(useHands)hands.wandTip?.let(::toRootLocal) else null
        val wishCup=if(useHands && !spells.writing)hands.wishCup?.let(::toRootLocal) else null
        // Palm-held World-in-Miniature snowglobe when unexpanded
        val globePalm=if(!bell.following && zoom<.22f && dragging<0 && showpiece.introPhase==IntroPhase.DONE) palms.firstOrNull {
            (hypot(it.x-baseRest.x,it.z-baseRest.z)<.38f && abs(it.y-baseRest.y)<.34f) ||
                (hasChapter(1) && it.y in -.58f.. .06f && it.z in -.91f..-.27f)
        } else null
        if(globePalm!=null){
            palmHoldPos=nearHead(Vector3(globePalm.x,globePalm.y+.088f,globePalm.z),.32f)
            palmHoldMix=min(1f,palmHoldMix+dt*5.5f)
            if(palmHoldMix>.96f && spells.snowPower==0f)unlockChapter(8,palmHoldPos)
        }else{
            palmHoldMix=max(0f,palmHoldMix-dt*4.5f)
        }
        val p=Vector3(
            baseRest.x+(palmHoldPos.x-baseRest.x)*palmHoldMix,
            baseRest.y+(palmHoldPos.y-baseRest.y)*palmHoldMix,
            baseRest.z+(palmHoldPos.z-baseRest.z)*palmHoldMix
        )
        rigPos=Vector3(p.x*(1-zoom)+cx*zoom+offset,p.y*(1-zoom)+(ground+.25f*h)*zoom,p.z*(1-zoom)+cz*zoom)
        rig.move(rigPos.x,rigPos.y,rigPos.z)
        if(useHands && showpiece.introPhase==IntroPhase.DONE && !showpiece.playing(t) && stockingReply==null){
            spells.sample(dt,globePalm?:if(expanded && mailed)palms.firstOrNull() else null,wandTip,hands.burst?.let(::toRootLocal))
        }else spells.cancelInput()
        if(useHands && !spells.writing && hands.clap && showpiece.introPhase==IntroPhase.DONE) toggleAuroraNight()
        if(useHands && !spells.writing){
            (hands.launch?:hands.gust)?.let { g->
                val o=toRootLocal(Vector3(g.origin.x,g.origin.y,g.origin.z))
                val tip=toRootLocal(Vector3(g.origin.x+g.velocity.x,g.origin.y+g.velocity.y,g.origin.z+g.velocity.z))
                val vel=Vector3(tip.x-o.x,tip.y-o.y,tip.z-o.z)
                if(showpiece.introPhase==IntroPhase.WAITING_WAND){
                    showpiece.startBloom(t)
                }else if(showpiece.introPhase==IntroPhase.DONE){
                    if(hands.launch!=null)showpiece.onHandThrowOrGust(o,vel,g.strength,t) else showpiece.snowGust(o,vel,g.strength,t)
                }
            }
        }
        val headLocal=head.latestData?.hmdPose?.position?.let(::toRootLocal)
        val countdownRem=if(countingDown) (countdownUntil-t).coerceAtLeast(0f) else 0f
        val introActive=showpiece.introPhase!=IntroPhase.DONE || countingDown
        val previewSite=site!=null && !cleanMode && !introActive && (Desk.visible || t<previewUntil)
        showpiece.update(t,dt,zoom,cx,ground,cz,h,roomFloor,palms,cast,if(spells.writing)null else wandTip,wishCup,headLocal,floor.scanning || waitPermission || guideStep==0,countdownRem,if(site==null)PropFit(false,listOf(-.72f to .61f,.72f to .61f,null,null,null)) else floor.propFit,if(site==null)null else floor.decor,previewSite)
        if(night.active){
            val ready=!introActive && !showpiece.playing(t) && zoom>.8f && stockingReply==null && !floor.scanning && !waitPermission
            night.frame(dt,ready,hands.wandTip?.let(::toRootLocal),hands.wishCup!=null,showpiece.starWorld)
        }
        evening.frame(t,zoom,cx,ground,cz,h,!introActive && !showpiece.playing(t) && !north.hunting)
        val globeShrink=1f-.61f*palmHoldMix*(1f-zoom)
        world.size((1+zoom*(2.65f*h-1))*globeShrink).rotate(pitch=15f*(1-zoom),roll=-offset*40)
        plaque.move(0f,.157f*(1-zoom)+zoom*.67f*h,.015f+.74f*h*zoom).size(1f-zoom+zoom*1.62f*h)
        val editing=zoom<.25f
        pads.forEach { if(it.selfEnabled!=editing)it.enabled=editing }
        controls.forEachIndexed { i,e->
            val essential=i==10 || i==17 || i==18
            val show=!cleanMode && !Desk.visible && !north.finale && !night.finale && !introActive && !showpiece.playing(t) && essential && (editing || i!=17)
            if(e.selfEnabled!=show)e.enabled=show
        }
        signs.enabled=false
        trim.enabled=editing
        orbit.enabled=w.awakened && !north.finale && w.cells.any {it?.piece==Piece.TRAIN}
        lights.enabled=editing && w.aurora
        controls[10].move(.478f,-.184f+.62f*zoom,-1.13f)
        // Keep the desk ray well above the nearer star chime, including its animated rim.
        controls[18].move(.478f,if(night.active).133f else .274f-.34f*zoom,-1.13f)
        controls[10].size(1-.20f*zoom)
        padFaces.forEachIndexed { i,e->
            val show=editing && (w.cells[i]==null || (i==cell && w.awakened))
            if(e.selfEnabled!=show)e.enabled=show
        }
        bulbs.forEachIndexed {i,e->e.enabled=editing;e.size(.25f+.09f*sin(t*2.8f+i)+burst*.25f)}
        dome.enabled=zoom<.45f;glints.enabled=dome.selfEnabled
        trainAngle=(trainAngle-dt*42f*(if(north.express)3.1f else if(evening.resting).55f else showpiece.trainSpeed(t)))%360f
        orbit.rotate(yaw=trainAngle)

        face.rotate(
            yaw=bell.deerLookYaw,
            roll=sin(t*1.6f)*4.5f+bell.deerTiltRoll,
            pitch=burst*12+sin(t*2.2f)*2-bell.deerNibble*16f+bell.deerLookPitch
        )
        val blinkY=if(t%3.6f<.12f) .11f else 1f-.78f*bell.deerEyeSquint
        eyes.pose.setScaleVector(Vector3(1f,blinkY,1f))
        lights.rotate(yaw=sin(t*.6f)*12)
        val target=if(ghost.selfEnabled)near else cell
        focus.enabled=editing && target>=0
        if(target>=0){
            val p=pads[target].convertPositionTo(Vector3.ZERO,world)
            focus.move(p.x,p.y,p.z)
        }
        flakes.forEachIndexed { i,f->
            val show=(w.snow || burst>0) && zoom<.66f && (!evening.budget || i<34)
            if(f.selfEnabled!=show)f.enabled=show
            if(show){
                val h=1-((t*(.14f+i%7*.012f)+i*.618f)%1)
                val a=i*2.4f+t*.48f+burst*4
                val r=(.04f+i%13*.021f)*sqrt(1-(h-.43f).pow(2)*2.6f)
                f.move(r*cos(a),.016f+.496f*h,r*sin(a))
            }
        }
    }
}
