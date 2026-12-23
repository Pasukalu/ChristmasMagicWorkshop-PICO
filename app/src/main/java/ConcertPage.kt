package studio.northwindow.workshop.content

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import kotlin.math.*

private val gold=Color(0xffffd48e)
private val mint=Color(0xff86efdc)

private class ConcertDisplay(val offset:Int) {
    val time=mutableIntStateOf(0)
    var run by mutableStateOf<CatchRun?>(null)
    var points by mutableIntStateOf(0)
    var combo by mutableIntStateOf(0)
    var paused by mutableStateOf(false)
    var feedback by mutableStateOf("")
    var ended by mutableStateOf(false)
    var failed by mutableStateOf(false)
    fun sync(ms:Int){
        time.intValue=ms
        val game=run?:return
        val judged=judgedMs(ms,offset)
        game.advance(judged)
        points=game.score
        combo=game.chain
        feedback=if(judged-game.feedbackAt in 0..360)game.timing?.label.orEmpty() else ""
    }
}

@Composable internal fun ConcertPage(s:Studio,show:Orchestra,close:()->Unit)=with(Desk){
    val player=s.music
    val hud=remember(show){ConcertDisplay(player.tapOffset)}
    val previous=remember(show){player.record(show.cue)}
    LaunchedEffect(show){
        while(true){
            withFrameNanos{}
            if(!show.inRoom && hud.run==null)show.music?.let{hud.run=CatchRun(it.notes)}
            hud.sync(show.ms)
            if(show.error){hud.failed=true;break}
            if(show.finished){
                hud.run?.let{player.saveConcert(show,it)}
                hud.ended=true
                break
            }
        }
    }
    card{
        line{
            text(show.cue.title,19,true)
            Spacer(Modifier.weight(1f))
            if(!show.inRoom){
                val best=if(hud.ended && !s.preview)max(previous.score,hud.points) else previous.score
                text("得分 ${hud.points}    连击 ${hud.combo}    最佳 $best",16)
            }
            else text("房间合奏  ·  自由混音",16)
        }
        when{
            hud.failed->text("音频暂时无法播放，请重试。",16)
            hud.ended->hud.run?.let{game->
                val total=show.music!!.notes.size
                line{
                    text("★".repeat(game.stars)+"☆".repeat(3-game.stars),32,true)
                    text("命中 ${game.hits} / $total    正好 ${game.perfect}    最长连击 ${game.longest}",16)
                }
                text(when{
                    s.preview->"预览中，本次成绩不会写入存档。"
                    game.stars==3->"三颗星！铃铛为你点亮了整首曲子。"
                    else->"命中 50%、75%、95% 分别可得一、二、三颗星。"
                },16,muted=true)
            }
            show.inRoom->{
                line{
                    Artwork(s,"ost","原声封面",Modifier.size(152.dp).clip(RoundedCornerShape(14.dp)))
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(10.dp)){
                        text(if(s.evening.budget)"低负载模式已关闭音乐灯效" else "树灯跟着节奏亮起，小鹿铃铛也会起舞。",16,true)
                        text("收起面板后继续播放。再次打开工坊可调音或结束合奏。",15,muted=true)
                        pill("回房间欣赏",accent=true){
                            show.paused=false
                            hud.paused=false
                            if(!s.expanded)s.act(10)
                            close()
                        }
                    }
                }
            }
            else->{
                line{
                    text(when{
                        hud.paused->"已暂停"
                        hud.run==null->"正在准备乐谱…"
                        else->"音符到达圆环时，点击对应轨道"
                    },15,muted=true)
                    Spacer(Modifier.weight(1f))
                    text(hud.feedback,17,true)
                }
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){
                    for(lane in 0..1)Track(Modifier.weight(1f),show,hud,lane)
                }
            }
        }
        if(!hud.failed && !hud.ended){
            Canvas(Modifier.fillMaxWidth().height(4.dp)){
                val y=size.height/2
                val fraction=(hud.time.intValue.toFloat()/(show.music?.duration?:1)).coerceIn(0f,1f)
                drawLine(Color(0x33ffffff),Offset(0f,y),Offset(size.width,y),size.height,StrokeCap.Round)
                drawLine(gold,Offset(0f,y),Offset(size.width*fraction,y),size.height,StrokeCap.Round)
            }
            line{
                Balance.entries.forEach{mix->pill(mix.label,mix==player.balance){player.mix(mix)}}
                Spacer(Modifier.weight(1f))
                pill(if(hud.paused)"继续" else "暂停"){
                    hud.paused=!hud.paused
                    show.paused=hud.paused
                }
                pill(if(show.inRoom)"结束合奏" else "返回唱片"){player.endConcert()}
            }
        }else line{
            pill("返回唱片"){player.endConcert()}
            Spacer(Modifier.weight(1f))
            if(hud.ended){
                val next=Cue.album[(Cue.album.indexOf(show.cue)+1)%Cue.album.size]
                pill("下一首  ·  ${next.title}"){player.perform(next)}
            }
            pill(if(hud.failed)"重新加载" else "再演一次",accent=true){player.perform(show.cue,show.inRoom)}
        }
    }
}

@Composable private fun Track(modifier:Modifier,show:Orchestra,hud:ConcertDisplay,lane:Int){
    val tint=if(lane==0)gold else mint
    val shape=RoundedCornerShape(18.dp)
    val fill=remember(lane){Brush.verticalGradient(listOf(Color(0xff112c36),if(lane==0)Color(0xff60443b) else Color(0xff145653)))}
    Box(modifier.height(205.dp).spatialHoverEffect().clip(shape).background(fill)
        .border(1.dp,tint.copy(alpha=.42f),shape).clickable(enabled=!hud.paused){
            if(show.running){
                val ms=show.ms
                hud.run?.strike(judgedMs(ms,hud.offset),lane)
                hud.sync(ms)
            }
        }){
        Canvas(Modifier.fillMaxSize()){
            val x=size.width*.5f
            val y=size.height-55.dp.toPx()
            val target=Offset(x,y)
            val ms=hud.time.intValue
            val game=hud.run
            val chart=show.music
            val level=chart?.level(ms,lane)?:0f
            drawLine(tint.copy(alpha=.2f),Offset(x,0f),target,2.dp.toPx())
            drawCircle(tint.copy(alpha=.14f), (21+level*12).dp.toPx(),target)
            drawCircle(tint,16.dp.toPx(),target,style=Stroke(2.dp.toPx()))
            for(side in -1..1 step 2){
                drawLine(tint.copy(alpha=.55f),Offset(x+side*23.dp.toPx(),y),
                    Offset(x+side*(38+38*level).dp.toPx(),y),2.dp.toPx(),StrokeCap.Round)
            }
            if(game==null || chart==null)return@Canvas
            val age=judgedMs(ms,hud.offset)-game.feedbackAt
            if(game.feedbackLane==lane && age in 0..360){
                val good=game.timing==Timing.PERFECT || game.timing==Timing.EARLY || game.timing==Timing.LATE
                val u=age/360f
                val flash=(if(good)tint else Color(0xffff9480)).copy(alpha=1f-u)
                drawCircle(flash,(17+29*u).dp.toPx(),target,style=Stroke(3.dp.toPx()))
                if(good)for(i in 0..7){
                    val a=i*PI.toFloat()/4f
                    drawCircle(flash,2.5.dp.toPx(),target+Offset(cos(a),sin(a))*(20+31*u).dp.toPx())
                }
            }
            for(i in game.next until chart.notes.size){
                val note=chart.notes[i]
                val delta=note.at-ms
                if(delta>1500)break
                if(note.lane!=lane)continue
                val pos=Offset(x,y*(1-delta.coerceAtLeast(-130)/1500f))
                drawCircle(tint.copy(alpha=.22f),15.dp.toPx(),pos)
                drawCircle(tint,10.dp.toPx(),pos)
                drawCircle(Color.White,3.dp.toPx(),pos-Offset(3.dp.toPx(),3.dp.toPx()))
            }
        }
        Box(Modifier.align(Alignment.BottomCenter).padding(bottom=9.dp)){
            Desk.text(if(lane==0)"节奏" else "旋律",16,lane==0)
        }
    }
}
