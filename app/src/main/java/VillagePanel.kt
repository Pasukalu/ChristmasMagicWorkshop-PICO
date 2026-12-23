package studio.northwindow.workshop.content

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.*

@Composable internal fun VillagePanel(s:Studio,close:()->Unit) = with(Desk) {
    val v=s.village
    if(s.preview){
        card{text("请先结束拍片预览，再进入自由工坊。");pill("返回主线"){s.leavePreview()}}
        return@with
    }
    var boarding by remember(s,s.slot){mutableStateOf(false)}
    var confirm by remember(s,s.slot){mutableStateOf("")}
    line{
        pill("雪村地图",!v.festive){v.festive=false}
        pill("圣诞集市",v.festive){v.festive=true}
        Spacer(Modifier.weight(1f))
        pill("第一人称火车",accent=true){v.festive=true;boarding=true}
    }
    if(boarding){
        card{
            text(if(v.plan.track.isEmpty())"试乘示范村  ·  不会改动你的雪村" else "乘坐自己的列车  ·  全程沿本槽轨道行驶",19,true)
            text("请坐稳并保持原位。上车后先停靠，点发车再出发。转弯时如感不适，请暂停或下车。",16)
            line{
                pill("取消"){boarding=false}
                pill("进入驾驶室",accent=true){if(v.travel(true)){boarding=false;close()}}
            }
        }
        return@with
    }
    if(v.festive){Market(v,close);return@with}
    line{
        pill("摆件",!v.rails){v.rails=false}
        pill("铺轨",v.rails){v.rails=true}
        Spacer(Modifier.weight(1f))
        if(v.active)pill("回到旅程"){v.leave();close()}
        if(s.floor.scanning || s.waitPermission)text("正在扫描…",16)
        else{
            pill("观赏"){v.enter(true);close()}
            pill("立体编辑",accent=true){v.enter();close()}
        }
    }
    if(!v.rails){
        Supply.entries.filter{it!=Supply.CLOCK || s.night.book.complete}.chunked(6).forEach{ row->
            line{ row.forEach{k->pill(k.title,v.supply==k){v.supply=k}} }
        }
    }else{
        line{
            pill("环形线"){v.template(false)}
            pill("八字线"){v.template(true)}
            pill("移除轨道"){v.clearTrack()}
            pill(listOf("已停靠","慢车","快车","特快")[v.plan.speed]){v.speed()}
        }
        text("在地图上画一圈，松手自动闭合。路线不能经过建筑，可先移走摆件。",16,muted=true)
    }
    line{
        PlanMap(v)
        Column(verticalArrangement=Arrangement.spacedBy(8.dp),modifier=Modifier.weight(1f)){
            text(v.item?.kind?.title?:"雪村地图",19,true)
            text("${v.plan.items.size} / $MAX_BUILDINGS  ·  自动保存",15,muted=true)
            if(v.item!=null){
                line{pill("旋转"){v.turn()};pill("移除"){v.remove()}}
                line{pill("缩小"){v.resize(-1)};pill("放大"){v.resize(1)}}
            }
            line{pill("撤销"){v.undo()};pill("重做"){v.redo()}}
            text(if(v.clockHint)"观赏时点钟楼播放你的曲谱，再点停止。" else v.message,14,muted=true)
        }
    }
    if(confirm.isEmpty()){
        line{
            pill("示范村"){confirm="示范村"};pill("清空"){confirm="清空"}
            text("点地图放置，拖动移位。观赏时点雪地返回。",15,muted=true)
        }
    }else line{
        text("将替换本槽的自建雪村，主线不变。",16)
        pill("取消"){confirm=""}
        pill("确认$confirm",accent=true){v.replace(if(confirm=="清空")VillagePlan() else VillagePlan.example());confirm=""}
    }
    text("立体编辑时点摆件选中，捏住拖动。双手同时捏合后拉开或靠拢，松手调整大小。点上方图鉴回到地图。",15,muted=true)
}

@Composable private fun PlanMap(v:VillageEditor){
    val plan=v.plan
    var stroke by remember{mutableStateOf<List<GroundPoint>>(emptyList())}
    var drag by remember{mutableStateOf<GroundPoint?>(null)}
    Canvas(Modifier.width(431.dp).height(236.dp)
        .background(Color(0xfffff0d6),RoundedCornerShape(17.dp)).pointerInput(v,v.rails,plan){
            awaitEachGesture {
                val down=awaitFirstDown(requireUnconsumed=false)
                down.consume()
                fun local(p:Offset)=GroundPoint((p.x/size.width-.5f)*2.92f,(p.y/size.height-.5f)*1.60f)
                val start=local(down.position)
                val which=if(v.rails)-1 else v.pick(start)
                if(which>=0)v.select(which)
                var end=start
                val path=mutableListOf(start)
                try{
                    while(true){
                        val p=awaitPointerEvent().changes.firstOrNull{it.id==down.id}?:break
                        p.consume()
                        end=local(p.position)
                        if(!p.pressed){
                            if(v.rails)v.putTrack(path)
                            else if(which<0)v.place(end)
                            else if(end.distance(start)>.025f)v.relocate(which,end)
                            break
                        }
                        if(v.rails && path.size<768 && path.last().distance(end)>.022f){
                            path+=end;stroke=path.toList()
                        }else if(!v.rails)drag=end
                    }
                }finally{stroke=emptyList();drag=null}
            }
        }){
        val k=size.width/2.92f
        fun project(p:GroundPoint)=Offset(size.width*.5f+p.x*k,size.height*.5f+p.z*k)
        for(i in -7..7)for(j in -3..3)drawCircle(Color(0x33aa8245),2.dp.toPx(),
            project(GroundPoint(i*.19f,j*.19f)))
        for(i in plan.track.indices){
            val a=project(plan.track[i]);val b=project(plan.track[(i+1)%plan.track.size])
            drawLine(Color(0xff774931),a,b,7.dp.toPx(),StrokeCap.Round)
            drawLine(Color(0xffffbe61),a,b,2.dp.toPx(),StrokeCap.Round)
        }
        plan.items.forEachIndexed{i,b->
            val p=project(b.at);val r=b.radius*k
            drawCircle(Color(0x300b4336),r,Offset(p.x,p.y+3.dp.toPx()))
            drawCircle(Color(b.kind.color),r,p)
            val a=b.turns*PI.toFloat()/8
            drawCircle(Color.White,.21f*r,Offset(p.x+.57f*r*sin(a),p.y+.57f*r*cos(a)))
            if(i==v.selected)drawCircle(Color(0xff123b49),r+3.dp.toPx(),p,style=Stroke(3.dp.toPx()))
        }
        drag?.let{drawCircle(Color(0x99429783),k*(v.item?.radius?:v.supply.radius),project(it))}
        for(i in 1 until stroke.size)drawLine(Color(0xff137565),project(stroke[i-1]),project(stroke[i]),
            5.dp.toPx(),StrokeCap.Round)
    }
}
