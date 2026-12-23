package studio.northwindow.workshop.content

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect

private val brass=Color(0xffffd58e)
private val enamels=listOf(Color(0xff17695f),Color(0xff9c3c43),Color(0xff365886))
private val strokes=listOf(Color(0xff83eaca),Color(0xffffae95),Color(0xffb8d7ff))

@Composable private fun ChimeKeys(selected:Int,flash:Int,on:Boolean,choose:Boolean,press:(Int)->Unit){
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){
        NightWish.entries.forEachIndexed{i,wish->
            val lit=flash==i
            val focus=selected==i
            val shape=RoundedCornerShape(17.dp)
            Column(Modifier.weight(1f).height(111.dp).spatialHoverEffect()
                .background(if(lit)strokes[i] else enamels[i],shape)
                .border(if(focus || lit)3.dp else 1.dp,if(focus || lit)brass else strokes[i].copy(alpha=.42f),shape)
                .clickable(enabled=on){press(i)},
                horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
                Canvas(Modifier.size(48.dp)){
                    val w=size.width
                    val gold=if(lit)enamels[i] else brass
                    drawCircle(gold,.079f*w,Offset(.50f*w,.13f*w),style=Stroke(.04f*w))
                    val bell=Path().apply{
                        moveTo(.14f*w,.81f*w)
                        cubicTo(.35f*w,.64f*w,.15f*w,.20f*w,.50f*w,.20f*w)
                        cubicTo(.85f*w,.20f*w,.65f*w,.64f*w,.86f*w,.81f*w)
                        close()
                    }
                    drawPath(bell,gold)
                    drawCircle(gold,.07f*w,Offset(.5f*w,.9f*w))
                    repeat(i+1){k->
                        val x=w*(.5f+.092f*(k-i*.5f))
                        drawLine(enamels[i],Offset(x,.49f*w),Offset(x,.63f*w),.043f*w,StrokeCap.Round)
                    }
                }
                Spacer(Modifier.height(5.dp))
                Box(Modifier.background(enamels[i],RoundedCornerShape(9.dp)).padding(horizontal=9.dp,vertical=1.dp)){
                    Desk.text(if(choose)"${wish.bell}  ·  ${wish.title}" else "${i+1}   ${wish.bell}",16)
                }
            }
        }
    }
}

@Composable private fun BeatStrip(notes:String,lit:Int,playhead:Int=-1){
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
        repeat(NIGHT_LENGTH){i->
            val note=notes.getOrNull(i)
            val lane=note?.digitToIntOrNull()
            val shape=RoundedCornerShape(8.dp)
            val bg=when{
                i==playhead->Color(0xffa05724)
                lane!=null && i<lit->enamels[lane]
                i<lit->Color(0xff3e635c)
                else->Color(0x22ffffff)
            }
            Box(Modifier.weight(1f).height(32.dp).background(bg,shape)
                .border(1.dp,if(i==playhead)brass else Color(0x25ffffff),shape),
                contentAlignment=Alignment.Center){
                Desk.text(when{
                    i>=lit->"·"
                    lane!=null->(lane+1).toString()
                    else->"–"
                },16,i==playhead)
            }
        }
    }
}

@Composable internal fun NightPanel(s:Studio,close:()->Unit)=with(Desk){
    val n=s.night
    val g=n.game
    val book=g.book
    val choosing=g.phase==NightPhase.CHOOSE || g.phase==NightPhase.READY
    var blocked by remember{mutableStateOf(false)}
    card{
        line{
            text("第三章  ·  永恒的圣诞夜",20,true)
            Spacer(Modifier.weight(1f))
            text("钟声  ${book.progress} / 12    心愿信  ${Integer.bitCount(book.wishes)} / 3",15,muted=true)
        }
        BeatStrip(nightTune,book.progress)
        if(!g.active){
            text(when{
                blocked->"请先结束扫描和开场引导，再来敲钟。"
                book.complete && book.progress==12->"午夜钟已经敲响。可以再许一个心愿，或去工坊摆一座钟楼。"
                book.invited->"上次点亮的刻度还在。听完这一段，从下一个空格接着敲。"
                else->MIDNIGHT_INVITATION
            },16)
            line{
                val complete=book.progress==12
                pill(if(complete)"再许心愿" else "空间演奏",accent=true){
                    if(n.begin())close() else blocked=true
                }
                pill(if(complete)"面板许愿" else "面板演奏"){blocked=!n.begin(panel=true)}
                if(book.complete){
                    if(complete)pill("重奏三段"){blocked=!n.begin(panel=true,restart=true)}
                    pill("读心愿信"){close();n.readLetter(book.last!!)}
                }
            }
            text("敲三段短旋律，合捧双手再分开，或点钟许愿。面板演奏全程可点选。",14,muted=true)
        }else{
            text(when{
                g.phase==NightPhase.LISTEN->"第 ${g.verse+1} 段  ·  先看和听，记住亮起的顺序"
                g.phase==NightPhase.ANSWER && g.wrong->"试试「${NightWish.entries[g.expected].bell}」，已点亮的刻度都还在。"
                g.phase==NightPhase.ANSWER->"轮到你了  ·  第 ${g.verse+1} 段，第 ${g.cursor+1} / ${g.phrase.length} 音"
                g.phase==NightPhase.READY->"选中「${g.choice!!.title}」。可以改选，确认后回到雪村看灯会。"
                else->n.clue
            },16)
            val hint=if(g.guided || g.wrong)g.expected else g.choice?.ordinal?:-1
            ChimeKeys(hint,n.flash,choosing || g.phase==NightPhase.ANSWER,choosing){n.strike(it)}
            line{
                pill("稍后继续"){n.pause()}
                if(!choosing){
                    pill("再听一次"){n.demonstrate()}
                    if(g.phase==NightPhase.ANSWER)pill("亮灯提示",g.guided){n.hint()}
                }
                Spacer(Modifier.weight(1f))
                if(g.phase==NightPhase.READY)pill("点钟许愿",accent=true){if(n.confirm())close()}
                else pill("回到雪村",accent=true){close()}
            }
            text("进度自动保存。心愿灯会中，点钟可以提前收信。",14,muted=true)
        }
    }
}

@Composable internal fun NightAlbum(s:Studio,close:()->Unit)=with(Desk){
    val n=s.night
    val book=n.book
    if(!book.invited && book.song.isEmpty())return@with
    card{
        line{
            text("午夜邮局  ·  ${Integer.bitCount(book.wishes)} / 3",19,true)
            Spacer(Modifier.weight(1f))
            if(book.complete)text("钟楼已加入工坊",15,true)
        }
        if(book.song.isNotEmpty()){
            text("我的钟声  ·  ${book.bpm} BPM",15,muted=true)
            BeatStrip(book.song,book.song.length)
        }
        NightWish.entries.forEach{wish->
            if(book.has(wish))line{
                text("✦  ${wish.title}  ·  ${wish.bell}铃",16,true)
                Spacer(Modifier.weight(1f))
                pill("读信"){close();n.readLetter(wish)}
                if(n.available)pill("重看灯会"){if(n.replay(wish))close()}
            }
        }
        if(book.wishes!=7)text("回到第三章，选择不同的铃，收集三封心愿信。",15,muted=true)
    }
}

@Composable internal fun TuneStudio(s:Studio,back:()->Unit)=with(Desk){
    val n=s.night
    var notes by remember(s.slot){mutableStateOf(n.book.song)}
    var bpm by remember(s.slot){mutableIntStateOf(n.book.bpm)}
    var playing by remember{mutableStateOf(false)}
    var index by remember{mutableIntStateOf(-1)}
    var message by remember{mutableStateOf("")}
    val playable=NightBook.validSong(notes)
    fun stop(){playing=false;index=-1}
    fun add(note:Char){
        if(playing)return
        if(notes.length==NIGHT_LENGTH){message="十二拍已满。可撤一拍或保存。";return}
        notes+=note;message=""
        note.digitToIntOrNull()?.let{s.play(9+it)}
    }
    LaunchedEffect(playing){
        if(!playing)return@LaunchedEffect
        val tune=ChimeSequence(notes,bpm,.10f)
        var previous=withFrameNanos{it}
        while(!tune.done && playing){
            val time=withFrameNanos{it}
            if(tune.tick(((time-previous)*1e-9f).coerceIn(0f,.1f))){
                index=tune.index
                if(tune.lane>=0)s.play(9+tune.lane)
            }
            previous=time
        }
        stop()
    }
    card{
        line{
            text("我的钟声  ·  ${notes.length} / 12",20,true)
            Spacer(Modifier.weight(1f))
            text("速度",15,muted=true)
            nightTempos.forEach{tempo->pill(tempo.toString(),tempo==bpm){stop();bpm=tempo;message=""}}
        }
        BeatStrip(notes,notes.length,index)
        ChimeKeys(-1,if(playing)notes.getOrNull(index)?.digitToIntOrNull()?:-1 else -1,!playing,false){
            add('0'+it)
        }
        line{
            pill("休止"){add('-')}
            pill("撤一拍"){stop();notes=notes.dropLast(1);message=""}
            pill("清空草稿"){stop();notes="";message="只清空草稿，已存乐谱保留。"}
            Spacer(Modifier.weight(1f))
            pill(if(playing)"停止" else "试听",playing){
                if(playing)stop() else if(playable)playing=true else message="先敲一枚铃。"
            }
        }
        text(when{
            s.preview->"预览可试听，不会保存。"
            message.isNotEmpty()->message
            s.music.effects==0->"音效已关闭。返回唱片页调高音效即可听到铃声。"
            else->"点铃写下一拍。保存后，这段旋律会在第三章的灯会上响起。"
        },15,muted=true)
        line{
            pill("返回唱片"){stop();back()}
            pill("载入示范"){stop();notes=nightTune;message="示范曲已填入草稿。"}
            Spacer(Modifier.weight(1f))
            if(!s.preview)pill("保存到本槽",accent=true){
                if(playable){stop();n.saveSong(notes,bpm);message="已保存，在纪念册里可以看到你的曲谱。"}
                else message="至少要有一个铃声。"
            }
        }
    }
}
