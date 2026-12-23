package studio.northwindow.workshop.content

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.math.Vector3
import kotlin.math.*

internal class VillageScene(private val s:Studio){
    private val art=s.art
    private val scene=s.group(s.root).also{it.enabled=false}
    private val board=s.group(scene)
    private val deck=s.group(board).move(0f,.084f,0f)
    private val cursor=art.model("select",deck)
    private val tiles=List(MAX_BUILDINGS){s.group(deck)}
    private val used=List(MAX_BUILDINGS){mutableMapOf<Supply,Entity>()}
    private val hands=arrayOfNulls<Entity>(MAX_BUILDINGS)
    private var score:ChimeSequence?=null
    private var playingTower=-1
    private var lastTower=-1
    private var replayUntil=-1f
    private var tones=0
    private var beatAt=-10f
    private val shadows=tiles.map{art.model("shadow",it,mat=s.shadowMat)}
    private val track=List(TRACK_STEPS){art.model("railpiece",deck)}
    private val train=art.model("engine",deck).size(.62f)
    private val wheels=List(3){art.model("drivers",train).move(-.116f+.069f*it,.033f,0f)}
    private val steam=List(8){art.model("flake",train)}
    private val festival=VillageFestival(s,deck,scene)
    private val surfaces=mutableListOf<Entity>()
    private var riding=false
    fun greet(index:Int)=festival.greet(index)
    private val menu=StageLabel(s,scene,150,-.15f,.385f,-1.18f,1.14f)
    private val back=StageLabel(s,scene,151,.27f,.385f,-1.18f,.74f)
    private val statusPlate=StageLabel(s,scene,158,0f,.22f,-1.18f,.92f).also{it.show("")}
    private val controls=List(6){i->StageLabel(s,scene,152+i,(i-2.5f)*.184f,.233f,-1.16f,.44f)}
    private val captions=listOf("旋转","缩小","放大","撤销","车速","重做")
    private var distance=0f
    private var last:VillagePlan?=null
    private var lastPreview:Building?=null
    private var lastSelection=-1
    private var lastDisplay=false
    private var length=1f
    private var invalid=false
    init{
        art.model("snowtable",board)
        s.hit(s.group(board).move(0f,.04f,0f).also{surfaces.add(it)},150,3.03f,.079f,1.71f)
    }
    fun visible(on:Boolean){
        scene.enabled=on;score=null;playingTower=-1;lastTower=-1;replayUntil=-1f
        statusPlate.show("")
    }
    fun toggleTower(){
        if(lastTower>=0 && (playingTower>=0 || s.t<replayUntil))ringTower(lastTower)
    }
    fun ringTower(i:Int){
        if(playingTower==i){score=null;playingTower=-1;replayUntil=s.t+4f;return}
        val book=s.night.book
        score=ChimeSequence(book.song.ifEmpty{nightTune},book.bpm,0f)
        playingTower=i;lastTower=i;tones=0;beatAt=-10f
    }
    fun close(){festival.close();menu.close();back.close();statusPlate.close();controls.forEach{it.close()}}
    private fun bind(i:Int,b:Building){
        val tile=tiles[i]
        tile.enabled=true
        tile.move(b.at.x,.001f,b.at.z).rotate(yaw=b.turns*22.5f).size(b.factor)
        shadows[i].size(b.kind.radius*2.3f)
        val k=b.kind
        used[i].getOrPut(k){
            val g=s.group(tile)
            val model=art.model(k.mesh,g).size(k.scale)
            if(k==Supply.BOX)model.move(0f,.079f*k.scale,0f)
            when(k){
                Supply.CLOCK->{
                    val clock=art.model("winterclock",model).move(0f,.30f,0f)
                    hands[i]=art.model("minutearm",clock).move(0f,0f,.038f)
                }
                Supply.HOUSE,Supply.LAMP,Supply.STATION->{
                    val y=if(k==Supply.STATION).294f else if(k==Supply.LAMP).134f else .086f
                    art.model("spark",model,"halo",BlendingMode.ADD)
                        .move(0f,y,if(k==Supply.STATION).13f else .09f).size(.92f)
                }
                Supply.FIRE->{
                    art.model("flame1",model).move(0f,.20f,.10f)
                    art.model("stockings",model)
                    art.model("spark",model,"halo",BlendingMode.ADD).move(0f,.30f,.2f).size(2.2f)
                }
                Supply.FIR->art.model("spark",model,"halo",BlendingMode.ADD).move(0f,.805f,.025f)
                else->Unit
            }
            s.hit(s.group(g).move(0f,k.height*.5f,0f).also{surfaces.add(it)},120+i,k.radius*1.49f,k.height,k.radius*1.45f)
            g
        }
        used[i].forEach{(kind,node)->node.enabled=kind==k}
    }
    private fun setTrack(points:List<GroundPoint>){
        distance=0f;length=0f
        track.forEachIndexed { i,e->
            e.enabled=points.isNotEmpty()
            if(e.selfEnabled){
                val a=points[i];val b=points[(i+1)%points.size]
                val len=a.distance(b)
                length+=len
                e.move((a.x+b.x)*.5f,.001f,(a.z+b.z)*.5f).rotate(yaw=-atan2(b.z-a.z,b.x-a.x)*57.29578f)
                e.pose.setScaleVector(Vector3(len,1f,1f))
            }
        }
        train.enabled=points.isNotEmpty()
    }
    fun frame(t:Float,dt:Float,x:Float,y:Float,z:Float,h:Float,plan:VillagePlan,selected:Int,
              preview:Building?,display:Boolean,status:String){
        val ride=s.village.ride!=null
        if(!ride)board.move(x,y,z).size(h).rotate()
        if(last!==plan || selected!=lastSelection || preview!=lastPreview || display!=lastDisplay){
            if(last==null || last?.track!=plan.track)setTrack(plan.track)
            tiles.forEachIndexed { i,e->
                val b=if(i==selected && preview!=null)preview else plan.items.getOrNull(i)
                if(b==null)e.enabled=false else bind(i,b)
            }
            val focus=preview?:plan.items.getOrNull(selected)
            cursor.enabled=focus!=null && !display
            if(focus!=null)cursor.move(focus.at.x,.015f,focus.at.z).size((focus.radius+.04f)/.072f)
            invalid=preview!=null && !plan.fits(preview,selected)
            last=plan;lastSelection=selected;lastPreview=preview;lastDisplay=display
        }
        if(ride!=riding){
            riding=ride
            surfaces.forEach{it.enabled=!ride}
        }
        if(display)plan.items.forEachIndexed{i,b->
            if(b.kind==Supply.FIR)festival.decorate(i,used[i].getValue(Supply.FIR))
        }
        festival.frame(plan,t,dt,display,board)
        if(cursor.selfEnabled)cursor.rotate(yaw=t*40f)
        if(Desk.visible || !display){score=null;playingTower=-1;lastTower=-1;replayUntil=-1f}
        score?.let{melody->
            if(melody.tick(dt)){
                if(melody.done){
                    score=null;playingTower=-1;replayUntil=t+4f
                    android.util.Log.i(TAG,"Tower finished: ${melody.notes.length} beats, $tones note events")
                }
                else if(melody.lane>=0){
                    val p=tiles[playingTower].convertPositionTo(Vector3(0f,.35f,0f),s.root)
                    s.playSpatial(9+melody.lane,p,0f);beatAt=t;tones++
                }
            }
        }
        statusPlate.show(when{
            playingTower>=0 && s.music.effects==0->"音效关闭  ·  点此停止"
            playingTower>=0->"钟楼演奏  ·  点此停止"
            t<replayUntil->"点此再听一次"
            else->""
        },playingTower>=0)
        plan.items.forEachIndexed{i,item->
            if(item.kind==Supply.CLOCK){
                val e=hands[i]
                val pulse=if(playingTower==i)(1f-(t-beatAt)*3f).coerceIn(0f,1f) else 0f
                e?.rotate(roll=if(playingTower==i)-30f*((score?.index?:-1)+1) else -(t*6f)%360f)
                e?.size(1f+.18f*pulse)
            }
        }
        val show=!Desk.visible && !display
        val name=plan.items.getOrNull(selected)?.kind?.title
        menu.show(when{
            !show->""
            invalid->"这里太挤了，请换个位置"
            status.isNotEmpty()->status
            name!=null->"$name  ·  轻点打开图鉴"
            else->"自由工坊  ·  打开图鉴"
        },invalid)
        back.show(if(show)"回到旅程" else "",true)
        controls.forEachIndexed{i,label->
            label.show(if(!show)"" else if(i==4)"车速 ${plan.speed}" else captions[i])
        }
        val points=plan.track
        train.enabled=points.isNotEmpty() && !ride
        if(train.selfEnabled){
            distance=(distance+dt*plan.speed*.48f)%length
            val index=distance/length*points.size
            val i=index.toInt()%points.size
            val a=points[i];val b=points[(i+1)%points.size]
            val p=a.mix(b,index-index.toInt())
            val prev=points[(i+points.size-1)%points.size]
            val next=points[(i+2)%points.size]
            val aft=prev.mix(a,index-index.toInt());val fore=b.mix(next,index-index.toInt())
            train.move(p.x,.039f,p.z).rotate(yaw=atan2(fore.z-aft.z,aft.x-fore.x)*57.29578f)
            wheels.forEach{it.rotate(roll=distance*2800f)}
            steam.forEachIndexed{j,e->
                val u=(t*.87f+j*.125f)%1f
                e.enabled=plan.speed!=0
                if(e.selfEnabled)e.move(-.114f+.18f*u,.203f+.29f*u,.021f*sin(u*5+j))
                    .size(3.8f*sin(PI.toFloat()*u))
            }
        }
    }
}
