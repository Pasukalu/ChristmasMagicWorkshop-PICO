package studio.northwindow.workshop.content

import android.graphics.BitmapFactory
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect

@Composable internal fun Artwork(s:Studio,file:String,description:String,modifier:Modifier){
    val art=remember(s,file){
        s.ctx.assets.open("art/$file.png").use{
            BitmapFactory.decodeStream(it,null,BitmapFactory.Options().apply{inSampleSize=if(file=="title")4 else 2})
        }?.asImageBitmap()
    }
    if(art!=null)Image(art,description,modifier)
}

@Composable internal fun MusicPage(s:Studio,close:()->Unit)=with(Desk){
    val player=s.music
    var writing by remember(s.slot){mutableStateOf(false)}
    DisposableEffect(player){onDispose{
        val active=player.concert
        if(active!=null && (!active.inRoom || active.paused || active.error))player.endConcert()
    }}
    val show=player.concert
    if(show!=null){
        key(show){ConcertPage(s,show,close)}
        return@with
    }
    if(writing){
        TuneStudio(s){writing=false}
        return@with
    }
    card{
        line{
            Column(Modifier.width(202.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
                Artwork(s,"ost","圣诞魔法工坊原声封面",Modifier.size(154.dp).clip(RoundedCornerShape(15.dp)))
                text(if(player.muted)"音乐已关闭" else player.now?.title?:"准备播放",17,true)
                text("演奏之星   ${Cue.album.sumOf{player.record(it).stars}} / 15",14,muted=true)
                pill("我的钟声  ·  写谱"){writing=true}
            }
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(6.dp)){
                line{
                    text("星光音乐会",18,true)
                    val track=player.now
                    if(track!=null && track in Cue.album && !player.muted){
                        pill("音符挑战",accent=true){player.perform(track)}
                        pill("房间合奏"){player.perform(track,inRoom=true)}
                    }
                }
                Cue.album.forEachIndexed{i,c->
                    val chosen=player.now==c && !player.muted
                    Row(Modifier.fillMaxWidth().spatialHoverEffect()
                        .background(if(chosen)Color(0xff216a68) else Color(0x1effffff),RoundedCornerShape(14.dp))
                        .clickable{player.select(c)}.padding(horizontal=14.dp,vertical=9.dp),
                        verticalAlignment=Alignment.CenterVertically){
                        text("0${i+1}   ",15,true)
                        text(c.title,17)
                        Spacer(Modifier.weight(1f))
                        val stars=player.record(c).stars
                        if(stars>0)text("★".repeat(stars)+"   ",14,true)
                        text(c.time,15,muted=!chosen)
                    }
                }
            }
        }
        line{
            pill("自动配乐",player.manual==null && !player.muted){player.select(null)}
            pill(if(player.muted)"开启音乐" else "关闭音乐",accent=player.muted){player.toggle()}
            Spacer(Modifier.weight(1f))
            pill("铃铛旧曲",player.manual==Cue.BELL){player.select(Cue.BELL)}
            pill("雪村旧曲",player.manual==Cue.VILLAGE){player.select(Cue.VILLAGE)}
        }
    }
    card{
        line{
            text("音乐  ${player.volume} / 5",16,true)
            pill("轻一点"){player.adjust(true,-1)};pill("响一点"){player.adjust(true,1)}
            Spacer(Modifier.weight(1f))
            text("音效  ${player.effects} / 5",16,true)
            pill("−"){player.adjust(false,-1)};pill("+"){player.adjust(false,1)}
        }
        line{
            text("点按补偿  ${player.tapOffset} ms",16,true)
            Spacer(Modifier.weight(1f))
            pill("−20 ms"){player.setOffset(player.tapOffset-20)}
            pill("+20 ms"){player.setOffset(player.tapOffset+20)}
            pill("归零"){player.setOffset(0)}
        }
        text("跟着圆环点按。经常显示「稍晚」就调高，常显示「稍早」就调低。仅影响音符挑战。",14,muted=true)
    }
}

@Composable internal fun EveningPage(s:Studio,close:()->Unit)=with(Desk){
    val e=s.evening
    card{
        text("雪村光影",21,true)
        line{
            LightScene.entries.forEach{m->pill(m.label,e.mood==m){e.light(m);close()}}
        }
        text(e.mood.description,16,muted=true)
        line{
            pill(if(e.snow)"暂停飘雪" else "恢复飘雪",e.snow){e.setWeather(!e.snow)}
            pill("精简特效",e.lightMode){e.performance()}
            text("减少雪花和星光数量",15,muted=true)
        }
    }
    card{
        text("平安夜陪伴",21,true)
        text("收起菜单和任务提示，让邮车慢下来，听听炉火。铃铛会打盹，知更鸟会飞过树梢。",16,muted=true)
        if(s.hasChapter(16) && !s.preview){
            text("轻点树、铃铛或底座，选择退出陪伴。也可直接双击。",17,true)
            if(s.floor.scanning || s.waitPermission)text("等待扫描结束",16)
            else line{
                pill("开始陪伴",accent=true){close();e.start()}
                pill("观赏自建雪村"){close();s.village.enter(true)}
            }
        }else text("送达第一封信后即可开启。",16,true)
    }
}

@Composable private fun SealButton(ink:Ink,open:()->Unit){
    Canvas(Modifier.size(72.dp).spatialHoverEffect().clickable(onClick=open)){
        drawCircle(Color(0xff7d2526))
        drawCircle(Color(0xffb94137),radius=size.width*.456f)
        drawCircle(Color(0xff862b2b),radius=size.width*.384f)
        fun at(p:PenPoint)=Offset(size.width*(.18f+.64f*p.x),size.height*(.18f+.64f*p.y))
        for(stroke in ink)stroke.forEachIndexed{i,p->
            if(i==0)drawCircle(Color(0xffffd597),1.7.dp.toPx(),at(p))
            else drawLine(Color(0xffffd597),at(stroke[i-1]),at(p),2.7.dp.toPx(),StrokeCap.Round)
        }
    }
}

@Composable internal fun MemoryPage(s:Studio,close:()->Unit)=with(Desk){
    if(s.preview){
        card{text("预览中不会记录纪念品。");pill("返回主线"){s.leavePreview()}}
        return@with
    }
    card{
        if(s.prefs.getBoolean("auroraTicket.${s.slot}",false)){
            text("✦  极光列车纪念票  ·  001",20,true)
            text("雪村站  →  极光环线  →  雪村站",16)
            text("钟声响起，烟花照亮雪地。站台上的朋友们向你挥手。",15,muted=true)
        }else text("在「工坊」搭乘火车走完一圈，收藏极光列车纪念票。",15,muted=true)
    }
    NightAlbum(s,close)
    card{
        text("寄出的邮戳  ·  ${s.album.entries.size} / 6",20,true)
        if(s.album.entries.isEmpty())text("画一枚邮戳，送达的信会留在这里。",16,muted=true)
        else {
            line{
                s.album.entries.forEach{stamp->SealButton(stamp){close();s.archivedReply(stamp)}}
            }
            text("轻点火漆重读回信。这里保留本槽最近六枚不同的邮戳。",15,muted=true)
        }
    }
    card{
        val n=s.north
        val count=if(n.cleared)5 else n.step.count
        text("北极星碎片  ·  $count / 5",20,true)
        line{
            PolarStep.entries.filter{it.keepsake.isNotEmpty()}.forEachIndexed{i,k->
                text(if(i<count)"✦ "+k.keepsake else "◇  未发现",15,gold=i<count,muted=i>=count)
            }
        }
        if(n.cleared)line{
            pill("翻阅结局信"){close();s.readStory(NORTH_REPLY)}
            if(s.hasChapter(16) && n.step==PolarStep.HOME)pill("重看列车"){close();n.replayEnding()}
        }
    }
    card{
        val records=Cue.album.associateWith{s.music.record(it)}
        val stars=records.values.sumOf{it.stars}
        text("星光音乐会  ·  $stars / 15",19,true)
        if(records.values.none{it.score>0}){
            text("在「音乐」里完成音符挑战，把演奏票根留在这里。",15,muted=true)
        }else{
            records.forEach{(cue,record)->
                if(record.score>0)line{
                    text(cue.title,16)
                    Spacer(Modifier.weight(1f))
                    text("最佳  ${record.score}",15,muted=true)
                    text("★".repeat(record.stars)+"☆".repeat(3-record.stars),16,true)
                }
            }
            if(stars==15)text("五曲满星  ·  铃铛的圣诞首席乐手",16,true)
        }
    }
    card{
        val f=s.bell.friend
        text("与铃铛的冬天  ·  ${Integer.bitCount(f.badges)} / 4",19,true)
        line{
            Kindness.entries.forEach{ text((if(f.has(it))"✦ " else "◇ ")+it.badge,15,gold=f.has(it),muted=!f.has(it)) }
        }
        text("掌心魔法  ·  ${Integer.bitCount(s.spells.collection)} / 5",19,true)
        line{
            Spell.entries.forEach{val got=s.spells.collection and (1 shl it.ordinal)!=0
                text((if(got)"✦ " else "◇ ")+it.label,15,gold=got,muted=!got)}
        }
    }
}
