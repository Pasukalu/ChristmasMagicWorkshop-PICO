package studio.northwindow.workshop.content

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import com.pico.spatial.ui.platform.containers.*

internal object Desk {
    var current by mutableStateOf<Studio?>(null)
    private var page by mutableIntStateOf(0)
    private val writing get()=page==1
    var visible by mutableStateOf(false)
    val drawing get()=visible && writing
    val journey get()=page==0
    fun open(s:Studio,pen:Boolean){
        current=s
        page=when{
            pen->1
            s.music.concert?.inRoom==true->7
            else->0
        }
        s.ctx.openWindowContainer("keepsake","keepsake")
    }
    fun openVillage(s:Studio){open(s,false);page=5}
    fun detach(s:Studio){
        if(current!==s)return
        current=null
        runCatching { s.ctx.closeWindowContainer("keepsake","keepsake") }
    }
    @Composable internal fun text(line:String,size:Int=18,gold:Boolean=false,muted:Boolean=false){
        val col=when{
            gold->Color(0xffffd48e)
            muted->Color(0xffb9ccd1)
            else->Color(0xfff6f9fa)
        }
        BasicText(line,style=TextStyle(color=col,fontSize=size.sp))
    }
    @Composable internal fun pill(label:String,active:Boolean=false,accent:Boolean=false,tab:Boolean=false,action:()->Unit){
        val bg=when{
            accent->Color(0xffb84339)
            active->Color(0xff2b7a78)
            else->Color(0x33ffffff)
        }
        val border=if(active||accent) Color(0x66ffe1a8) else Color(0x28ffffff)
        Box(Modifier.spatialHoverEffect()
            .background(bg,RoundedCornerShape(50))
            .border(1.dp,border,RoundedCornerShape(50))
            .clickable(onClick=action)
            .padding(horizontal=if(tab)12.dp else 16.dp,vertical=10.dp)){
            text(label,16)
        }
    }
    @Composable internal fun card(body:@Composable ColumnScope.()->Unit){
        Column(Modifier.fillMaxWidth()
            .background(Color(0x22ffffff),RoundedCornerShape(20.dp))
            .border(1.dp,Color(0x24ffffff),RoundedCornerShape(20.dp))
            .padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp),content=body)
    }
    @Composable internal fun line(body:@Composable RowScope.()->Unit){
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp),
            verticalAlignment=Alignment.CenterVertically,content=body)
    }
    internal tailrec fun activity(c:Context):Activity?=when(c){
        is Activity->c
        is ContextWrapper->activity(c.baseContext)
        else->null
    }
    internal fun requestScan(s:Studio,ctx:Context){
        if(s.floor.mode==SurfaceMode.FLOAT)s.floor.setSurface(SurfaceMode.AUTO)
        if(s.floor.authorized())s.floor.scan() else {
            s.requestRoom()
            (activity(ctx)?:activity(s.ctx))?.requestPermissions(arrayOf(ROOM_PERMISSION),732)
        }
    }
    internal fun toggleHands(s:Studio,ctx:Context):String{
        if(s.ctx.authorized()){s.setHands(!s.enabledHands);return ""}
        val host=activity(ctx)?:activity(s.ctx)
        return if(host!=null){
            s.setHands(true)
            host.requestPermissions(arrayOf(HAND_PERMISSION),731)
            ""
        }else "请在系统应用权限中允许手部追踪"
    }
    @Composable fun Panel(){
        val s=current?:return
        val ctx=LocalContext.current
        val slot=s.slot
        val spot=s.room.spots[slot]
        val close={ s.ctx.closeWindowContainer("keepsake","keepsake");Unit }
        DisposableEffect(s){visible=true;onDispose{visible=false}}
        var charm by remember(s,slot,writing){mutableIntStateOf(if(s.hasChapter(1) && !s.mailed)0 else -1)}
        var ink by remember(s,slot){mutableStateOf(s.readInk())}
        var reset by remember(s,slot){mutableStateOf(false)}
        var message by remember(s,slot){mutableStateOf("")}
        var showNudge by remember { mutableStateOf(false) }
        Column(Modifier.fillMaxSize()
            .background(Color(0xe80d1e24),RoundedCornerShape(28.dp))
            .border(1.dp,Color(0x33ffffff),RoundedCornerShape(28.dp))
            .padding(22.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
            line{
                Artwork(s,"title","圣诞魔法工坊",Modifier.width(169.dp).height(64.dp))
                Spacer(Modifier.weight(1f))
                text("存档 0${slot+1}",17,gold=true)
                pill("换存档"){s.switchSlot()}
                pill("收起",accent=true){close()}
            }
            line{
                listOf("旅程","手绘","魔法","空间","铃铛","工坊","纪念册","音乐","光影").forEachIndexed { i,label->
                    pill(label,page==i,tab=true){
                        if(i!=5 && i!=3)s.village.leave()
                        if(i!=0)s.night.pause()
                        page=i
                    }
                }
            }
            key(page,slot){
            Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement=Arrangement.spacedBy(12.dp)){
            if(page==8)EveningPage(s,close)
            if(page==7)MusicPage(s,close)
            if(page==6)MemoryPage(s,close)
            if(page==5)VillagePanel(s,close)
            if(page==4)bellPage(s,close)
            if(page==2)magicPage(s,ctx,close)
            if(writing && s.preview){
                card{text("预览中不会改动手绘作品。");pill("返回主线"){s.leavePreview()}}
            }else if(writing){
                card{
                    line{
                        pill("祝福牌",charm<0){charm=-1}
                        repeat(5){ i->
                            pill("挂件${i+1}"+if(s.charms.used[i])" ✦" else "",charm==i){charm=i}
                        }
                    }
                    if(charm>=0) key(slot,charm){
                        var drawing by remember{mutableStateOf(s.charms.read(charm))}
                        text(if(charm==0 && s.mailed)"信已封好。改画挂件不会改变寄出的邮戳。" else if(charm==0 && s.hasChapter(1))"画一笔，寄出你的圣诞信。也可以用星星邮戳。" else "画好挂上树，捏住姜饼拖到树枝上。",16,muted=true)
                        LetterPad(drawing,true){drawing=it}
                        line{
                            pill("撤一笔"){drawing=drawing.dropLast(1)}
                            pill("清空"){drawing=emptyList()}
                            if(charm==0)pill("星星邮戳"){drawing=listOf(listOf(PenPoint(.5f,.1f),PenPoint(.74f,.86f),PenPoint(.12f,.38f),PenPoint(.88f,.38f),PenPoint(.26f,.86f),PenPoint(.5f,.1f)))}
                        if(drawing.isNotEmpty())pill(if(charm==0 && !s.mailed && s.hasChapter(1))"寄出" else "挂上树",accent=true){if(charm==0)s.post(drawing) else s.charms.save(charm,drawing);close()}
                            else if(charm!=0 && s.charms.used[charm])pill("移除挂件"){s.charms.save(charm,emptyList())}
                        }
                    } else {
                    text("写给今年圣诞的一句话",22,gold=true)
                    text("眼动注视并捏合书写，松手换笔。保存后会高对比度挂在圣诞树前。",16,muted=true)
                    LetterPad(ink){ink=it}
                    line{
                        pill("撤一笔"){ink=ink.dropLast(1)}
                        pill("清空"){ink=emptyList()}
                        pill("换题签"){s.act(15)}
                        Spacer(Modifier.weight(1f))
                        pill("保存祝福",accent=true){s.saveInk(ink);close()}
                    }
                    text("空白保存可隐藏祝福牌。",15,muted=true)
                    }
                }
            }else if(page==0 && s.night.active){
                NightPanel(s,close)
            }else if(page==0){
                if(s.night.available)NightPanel(s,close)
                card{
                    if(!s.night.available){
                        text(s.chapterTitle,20,gold=true)
                        text(s.instruction)
                    }else text("旅程设置",18,true)
                    line{
                        pill(if(s.preview)"返回主线" else "拍片预览",active=s.preview){close();if(s.preview)s.leavePreview() else s.unlockAllSandbox()}
                        if(!s.preview)pill("重新送信",reset){reset=!reset}
                        pill(if(s.music.muted)"开启音乐" else "关闭音乐"){s.act(8)}
                        if(s.hasChapter(16) && !s.preview)pill("陪伴模式"){page=8}
                    }
                    if(reset && !s.preview)line{
                        text("重置本槽送信进度？保留手绘。",16)
                        pill("取消"){reset=false}
                        pill("确认重寄",accent=true){close();s.resetQuest()}
                    }
                    if(!s.hasChapter(16))text("球中金灯对应房间里的灯。找不到目标时，轻点上方提示牌即可获得帮助。",15,muted=true)
                }
                if(s.hasChapter(16) && !s.preview)card{
                    text("第二章  ·  消失的北极星",20,true)
                    val step=s.north.step
                    text(when(step){
                        PolarStep.INVITE->"邮车迷了路。铃铛留下一封新信，等你和它一起找回五片星光。"
                        PolarStep.HOME->"北极星重新亮起，回家的邮车又有了方向。"
                        else->step.clue
                    },16,muted=true)
                    line{
                        if(step==PolarStep.HOME){
                            pill("重看极光列车",accent=true){close();s.north.replayEnding()}
                            pill("再找一次"){close();s.north.begin(true)}
                            pill("读结局信"){close();s.north.begin()}
                        }else{
                            pill(if(step==PolarStep.INVITE)"读新来信" else "继续寻星",accent=true){close();s.north.begin()}
                            if(s.north.hunting)pill("暂停寻星"){s.north.pause()}
                        }
                        pill("第一封回信"){close();s.deliveryReply(s.rigPos)}
                    }
                }
                if(!s.night.unlocked && !s.preview)card{
                    text("第三章  ·  永恒的圣诞夜",19,true)
                    text("找回北极星后，铃铛会带你去听午夜钟声。",16,muted=true)
                }
            }else if(page==3){
                card{
                    line{
                        text("空间适配",20,gold=true)
                        Spacer(Modifier.weight(1f))
                        pill(s.floor.status,accent=true){requestScan(s,ctx)}
                    }
                    line{
                        SurfaceMode.entries.forEach { m->
                            pill(m.label,s.floor.mode==m){s.floor.setSurface(m)}
                        }
                        Spacer(Modifier.weight(1f))
                        pill("-"){s.scaleScene(s.sceneScale-.1f)}
                        text("${(100*s.sceneScale).toInt()}%",16)
                        pill("+"){s.scaleScene(s.sceneScale+.1f)}
                    }
                    text(s.floor.report,15,muted=true)
                    line{
                        pill("家具深度遮挡 · 实验",s.floor.holdout){s.floor.toggleHoldout()}
                        text(s.floor.depthStatus,15,muted=true)
                    }
                }
            }
            if(page==0 && !s.night.active){
                card{
                    text("拍片与快捷互动",20,gold=true)
                    line{
                        pill("3秒倒计时开拍",accent=true){close();s.startFilmingCountdown()}
                        pill(if(s.cleanMode)"退出纯净视野" else "纯净无按钮视野",active=s.cleanMode){
                            s.setClean(!s.cleanMode)
                            if(s.cleanMode)close()
                        }
                        pill(if(s.w.aurora)"极光雪夜" else "暖炉金夜",active=s.w.aurora){s.toggleAuroraNight()}
                    }
                    line{
                        pill("飞出3D袜子回信"){close();s.openStockingReply()}
                        pill("重播指尖落雪"){close();s.replayIntro()}
                        pill("新手教程"){close();s.restartGuide()}
                    }
                    text("纯净模式会隐藏按钮，双击水晶球底座即可恢复界面。",15,muted=true)
                }
            }
            if(page==3){
                card{
                    line{
                        text("直觉手势  ·  "+s.handStatus,19,gold=true)
                        Spacer(Modifier.weight(1f))
                        pill(if(s.enabledHands && s.ctx.authorized())"关闭手势" else "开启手势",
                            active=s.enabledHands && s.ctx.authorized()){
                            message=toggleHands(s,ctx)
                        }
                        pill(if(showNudge)"收起微调" else "水晶球微调"){showNudge=!showNudge}
                    }
                    text(message.ifEmpty {
                        "摸鹿头：眯眼蹭手  ·  挥手扬雪，捏住再松手投球  ·  拍手：切换极光  ·  双掌合捧：知更鸟点灯  ·  摊掌喂姜饼、托球或接鸟"
                    },15,muted=true)
                    if(showNudge){
                        line{
                            text("位置："+spot.status,15,gold=true)
                            Spacer(Modifier.weight(1f))
                            pill("固定",active=spot.remembered){s.pin()}
                            pill("召回"){s.recall()}
                            pill("重定位"){s.restore()}
                            pill("清除"){s.forget()}
                        }
                        line{
                            pill("左"){s.nudge(-1,0,0)}
                            pill("右"){s.nudge(1,0,0)}
                            pill("升"){s.nudge(0,1,0)}
                            pill("降"){s.nudge(0,-1,0)}
                            pill("近"){s.nudge(0,0,1)}
                            pill("远"){s.nudge(0,0,-1)}
                        }
                    }
                }
            }
            }
            }
        }
    }

    @Composable private fun bellPage(s:Studio,close:()->Unit){
        val bell=s.bell
        val f=bell.friend
        if(s.preview){
            card{text("预览不记录亲密度");pill("返回主线"){s.leavePreview()}}
            return
        }
        card{
            line{
                text("小鹿铃铛",21,true)
                Spacer(Modifier.weight(1f))
                text("亲密度  ${f.hearts} / 12",18,true)
            }
            line{
                repeat(12){ i->Box(Modifier.weight(1f).height(7.dp)
                    .background(if(i<f.hearts)Color(0xffffce7d) else Color(0x30ffffff),RoundedCornerShape(5.dp))) }
            }
            text("摊掌喂姜饼，摸摸额头，或拿胡萝卜引它靠近。再扔个雪球，看看谁的鼻尖上沾了雪。",16,muted=true)
            line{
                pill("喂姜饼"){close();s.triggerDemoFeed()}
                pill("摸摸头"){close();bell.pet(s.t)}
                pill("胡萝卜"){close();bell.lure()}
                pill("追雪球"){close();bell.chase(s.t,0f)}
                pill("唤醒"){close();bell.call()}
            }
        }
        card{
            text("铃铛的衣橱",20,true)
            line{
                Costume.entries.forEach { c->
                    val locked=f.hearts<c.hearts
                    pill(if(locked)"${c.title} · ${c.hearts}心" else c.title,f.look==c){
                        if(locked)s.play(3) else {bell.wear(c);close()}
                    }
                }
            }
            val missing=Kindness.entries.filterNot{f.has(it)}
            if(f.available)pill("拆开铃铛叼来的礼物",accent=true){close();bell.gift()}
            else if(f.opened)text("已获得星光胸针。它会陪着铃铛过每一个冬天。",16,true)
            else text("再收集 "+missing.joinToString("、"){it.badge}+"，铃铛会送你一份礼物。",16,muted=true)
        }
    }

    @Composable private fun magicPage(s:Studio,ctx:Context,close:()->Unit){
        val magic=s.spells
        card{
            line{
                text("掌心里的圣诞",21,true)
                Spacer(Modifier.weight(1f))
                text("已学会  ${Integer.bitCount(magic.collection)} / ${Spell.entries.size}",16)
            }
            text("单手托球来回摇三下，房间会开始飘雪。双手捏住后向外拉开或向内合拢，松手展开或收回雪村。",16,muted=true)
            line{
                pill(if(s.expanded)"收回雪村" else "展开雪村"){close();s.act(10)}
                pill("摇球降雪",accent=true){close();magic.cast(Spell.SNOW)}
                pill(if(magic.houseLit)"熄灯" else "点亮小屋",magic.houseLit){close();magic.cast(Spell.LIGHT)}
            }
            text("邮路亮灯后，点掌中球里的小屋，雪村里的窗灯也会亮起。",15,muted=true)
        }
        card{
            line{
                text("星光画笔",20,true)
                Spacer(Modifier.weight(1f))
                if(!s.enabledHands || !s.ctx.authorized())pill("开启手势"){toggleHands(s,ctx)}
                else pill(if(magic.writing)"收笔" else "拿起画笔",accent=true){
                    magic.writing=!magic.writing;close()
                }
            }
            text("伸出一根食指，在面前画出手掌大的圆或一笔五角星，停顿一下。握拳片刻再张开可放烟花。轻点提示牌收笔。",16,muted=true)
            line{
                listOf(Spell.RING,Spell.COMET,Spell.BLOOM).forEach { spell->
                    pill(spell.label,magic.collection and (1 shl spell.ordinal)!=0){close();magic.cast(spell)}
                }
            }
        }
    }
}

internal object Guide {
    var current by mutableStateOf<Studio?>(null)
    fun open(s:Studio){
        current=s
        s.ctx.openWindowContainer("guide","guide")
    }
    fun close(s:Studio){
        runCatching { s.ctx.closeWindowContainer("guide","guide") }
    }
    fun detach(s:Studio){
        if(current!==s)return
        current=null
        close(s)
    }
    @Composable fun Panel(){
        val s=current?:return
        val ctx=LocalContext.current
        val step=s.guideStep
        if(step>=4){ close(s);return }
        val titles=listOf(
            "1 / 3  给雪村找个家",
            "2 / 3  让第一片雪落下",
            "挥手造雪 · 唤醒小雪人",
            "3 / 3  认识小鹿「铃铛」"
        )
        val bodies=listOf(
            "看看地面、墙面和书桌，再选择扫描。也可以直接在面前打开一座悬浮雪村。",
            "晶莹的六角雪花正落在你的食指尖！挥动手指如魔法棒，让四面光芒汇聚长出圣诞树。",
            "张开手掌轻挥扬起风雪（或捏住再松手投向小雪人），唤醒满地惊喜圣诞礼盒。",
            "摊开手掌喂一块星形姜饼，或者轻点小鹿。它有一封信等你来画。"
        )
        val cta=listOf("立即扫描","挥动魔法棒","扬雪唤礼盒","喂姜饼唤壁炉")
        Column(Modifier.fillMaxSize()
            .background(Color(0xec0e2128),RoundedCornerShape(26.dp))
            .border(1.dp,Color(0x40ffe1a8),RoundedCornerShape(26.dp))
            .padding(22.dp),verticalArrangement=Arrangement.SpaceBetween){
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                Desk.line{
                    Desk.text(titles[step],21,gold=true)
                    Spacer(Modifier.weight(1f))
                    Desk.pill("跳过教程"){s.skipGuide()}
                }
                Desk.text(bodies[step],17)
            }
            Desk.line{
                Desk.pill(if(s.floor.scanning)"正在扫描…" else if(s.waitPermission)"等待授权" else cta[step],accent=true){
                    when(step){
                        0->{
                            Desk.requestScan(s,ctx)
                            
                        }
                        1->s.triggerWandBloom()
                        2->s.triggerDemoSnow()
                        3->s.triggerDemoFeed()
                    }
                }
                if(step==0)Desk.pill("悬浮雪村"){s.floor.invalidate();s.floor.setSurface(SurfaceMode.FLOAT);s.waitPermission=false;s.requestFloor=false;s.advanceGuide(1)}
                if(step==0 && !s.ctx.authorized()){
                    Desk.pill("开启手势"){Desk.toggleHands(s,ctx)}
                }
                Spacer(Modifier.weight(1f))
                Desk.text("做完动作会自动进入下一步",15,muted=true)
            }
        }
    }
}
