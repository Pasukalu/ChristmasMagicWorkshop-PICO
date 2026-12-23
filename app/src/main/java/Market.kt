package studio.northwindow.workshop.content

import androidx.compose.runtime.*
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.Modifier

@Composable internal fun Market(v:VillageEditor,close:()->Unit)=with(Desk){
    val life=v.life
    var brush by remember{mutableIntStateOf(1)}
    val palette=listOf("取下","红球","冰晶","金球","星星")
    val tree=v.plan.items.any{it.kind==Supply.FIR}
    card{
        line{
            text("雪村天气",19,true)
            VillageSky.entries.forEach{w->pill(w.title,w==life.sky){v.style(life.copy(sky=w))}}
        }
        line{
            pill(if(life.people)"村民散步中" else "请村民出门",life.people){v.style(life.copy(people=!life.people))}
            if(v.giftReady)pill("拆开礼物",accent=true){v.unpack()}
            else pill("邀请圣诞老人",accent=true){if(v.travel(false))close()}
            pill("观赏雪村"){v.enter(true);if(v.active)close()}
        }
        text(if(v.giftReady)"圣诞老人送来一份礼物，点上方按钮拆开。" else if(life.visits==0)"看雪橇飞来，点礼物领一枚金星。观赏时点村民打招呼。" else
            "已拆开 ${life.visits} 份礼物  ·  金星已解锁，点村民打招呼。",15,muted=true)
    }
    card{
        text("装扮圣诞树  ·  先选挂件，再点枝头",19,true)
        line{
            palette.forEachIndexed{i,name->
                if(i<4 || life.visits>0)pill(name,brush==i){brush=i}
            }
            pill("清空挂件"){v.style(life.copy(charms="0".repeat(12)))}
        }
        listOf("树梢","中层","下层").forEachIndexed{row,title->
            line{
                text(title,16,true)
                for(j in 0..3){
                    val k=row*4+j
                    val c=life.charms[k].digitToInt()
                    pill(listOf("左","中左","中右","右")[j]+" · "+if(c==0)"空" else palette[c],c>0){
                        v.style(life.hang(k,brush))
                    }
                }
            }
        }
        if(tree)text("本槽的圣诞树共用这组挂件。点「观赏雪村」查看。",15,muted=true)
        else line{
            text("先在地图放一棵圣诞树，挂件会自动装上。",15,muted=true)
            pill("去摆树"){v.rails=false;v.supply=Supply.FIR;v.festive=false}
        }
    }
}
