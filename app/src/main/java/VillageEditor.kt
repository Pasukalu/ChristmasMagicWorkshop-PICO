package studio.northwindow.workshop.content

import androidx.compose.runtime.*
import com.pico.spatial.core.math.Vector3
import kotlin.math.*

/** Mutations are transactional. A cancelled drag never writes preferences or history. */
internal class VillageEditor(private val s:Studio) {
    private val key get()="village.${s.slot}"
    private fun load()=VillagePlan.read(s.prefs.getString(key,null)) ?:
        VillagePlan.read(s.prefs.getString("$key.last",null)) ?: VillagePlan.example()
    var plan by mutableStateOf(load())
        private set
    var selected by mutableIntStateOf(-1)
        private set
    var active by mutableStateOf(false)
        private set
    var display by mutableStateOf(false)
        private set
    var message by mutableStateOf("选一种摆件，轻点地图放置。拖动可移位。")
        private set
    var supply by mutableStateOf(Supply.HOUSE)
    var rails by mutableStateOf(false)
    private var renderer:VillageScene?=null
    private val sample by lazy{VillagePlan.example()}
    private val history=EditHistory()
    private var original:Building?=null
    private var monitorScale=1f
    private var scaling=false
    private var preview:Building?=null
    val item get()=plan.items.getOrNull(selected)
    private var statusUntil=-1f
    val clockHint get()=supply==Supply.CLOCK && s.t>statusUntil
    private fun say(line:String,bad:Boolean=false){
        message=line
        statusUntil=s.t+2.2f
        if(bad)s.play(3) else s.play(0)
    }
    private val lifeKey get()="living.${s.slot}"
    var life by mutableStateOf(VillageLife.read(s.prefs.getString(lifeKey,null)))
        private set
    var ride:CabRide?=null
        private set
    var seat=Vector3(0f)
        private set
    var giftReady by mutableStateOf(false)
        private set
    var visit=-1f
        private set
    var festive by mutableStateOf(false)
    val sampleRide get()=ride!=null && plan.track.isEmpty()
    fun style(next:VillageLife){
        if(s.preview || next==life)return
        life=next
        s.prefs.edit().putString(lifeKey,life.pack()).apply()
        s.play(9+life.charms.count{it!='0'}%3)
    }
    fun travel(train:Boolean):Boolean{
        enter(true)
        if(!active)return false
        if(train){
            seat=s.riderOrigin()
            ride=CabRide(plan.track.ifEmpty{loopTemplate()})
        }else{
            visit=0f
            s.play(10)
        }
        return true
    }
    fun unpack(){
        if(visit<9f)return
        val awarded=life.copy(visits=(life.visits+1).coerceAtMost(999))
        style(if(life.visits==0)awarded.hang(life.charms.indexOf('0').coerceAtLeast(0),4) else awarded)
        giftReady=false
        visit=-1f
        s.play(11)
    }
    fun switch(){
        life=VillageLife.read(s.prefs.getString(lifeKey,null))
        festive=false
        leave()
        plan=load();selected=-1;history.clear();rails=false;supply=Supply.HOUSE
        message="已载入 0${s.slot+1} 号雪村"
    }
    fun enter(show:Boolean=false){
        if(s.preview || s.floor.scanning || s.waitPermission || s.guideStep<4)return
        ride=null;visit=-1f;giftReady=false
        s.night.pause()
        s.end(false);s.closeStockingReply();s.spells.writing=false
        s.setClean(false)
        cancel()
        if(renderer==null)renderer=VillageScene(s)
        active=true;display=show;s.story.enabled=false
        renderer?.visible(true)
        if(!show && selected<0 && plan.items.isNotEmpty())selected=0
        s.suppress=s.t+.3f;s.play(2)
    }
    fun leave(){
        if(!active)return
        ride=null;visit=-1f;giftReady=false;cancel();renderer?.visible(false)
        active=false;display=false;s.story.enabled=true;s.suppress=s.t+.25f
    }
    fun close(){renderer?.close()}
    private fun change(next:VillagePlan?,i:Int=selected,record:Boolean=true,success:String="已自动保存"){
        if(s.preview)return
        if(next==null || !next.valid()){
            say("这里放不下，试试挪开摆件或移走铁轨。",true)
            return
        }
        selected=if(i in next.items.indices)i else -1
        if(plan==next)return
        if(record)history.record(plan)
        s.prefs.edit().putString("$key.last",plan.encode()).putString(key,next.encode()).apply()
        plan=next;say(success)
    }
    fun undo(){
        if(s.preview)return
        val p=history.undo(plan)?:return say("没有可撤销的操作",true)
        change(p,-1,false,"已撤销")
    }
    fun redo(){
        if(s.preview)return
        val p=history.redo(plan)?:return say("没有可重做的操作",true)
        change(p,-1,false,"已重做")
    }
    fun replace(next:VillagePlan)=change(next,-1)
    fun remove(){
        if(item!=null)change(plan.copy(items=plan.items.filterIndexed{i,_->i!=selected}),-1)
    }
    fun turn(){item?.let{change(plan.withItem(it.copy(turns=(it.turns+1)%16),selected))}}
    fun resize(delta:Int){
        val old=item?:return
        val next=old.copy(step=(old.step+delta).coerceIn(0,5))
        change(plan.withItem(next.moved(next.at),selected))
    }
    fun nudge(x:Float,z:Float){
        val old=item?:return
        change(plan.withItem(old.moved(GroundPoint(old.at.x+x,old.at.z+z)),selected))
    }
    fun speed(){change(plan.copy(speed=(plan.speed+1)%4))}
    fun putTrack(points:List<GroundPoint>){
        val loop=railLoop(points)
        if(loop.isEmpty()){say("请画一圈更大的轨道",true);return}
        change(plan.copy(track=loop),-1,success="已铺轨，列车会沿着手绘路线行驶")
    }
    fun template(eight:Boolean){change(plan.copy(track=loopTemplate(eight)),-1)}
    fun clearTrack(){change(plan.copy(track=emptyList()))}
    fun pick(p:GroundPoint):Int=plan.items.indexOfFirst{it.at.distance(p)<=it.radius+.035f}
    fun select(index:Int){if(index in plan.items.indices)selected=index}
    fun place(p:GroundPoint){
        if(supply==Supply.CLOCK && !s.night.book.complete)return
        if(plan.items.size>=MAX_BUILDINGS){say("雪村已满，可先移走一件摆件",true);return}
        change(plan.place(supply,p),plan.items.size)
    }
    fun relocate(index:Int,p:GroundPoint){
        val old=plan.items.getOrNull(index)?:return
        change(plan.withItem(old.moved(p),index),index)
    }
    fun tap(id:Int){
        ride?.let{trip->
            when(id){
                160->trip.running=!trip.running
                161->trip.brisk=!trip.brisk
                162,170,150->{ride=null;Desk.openVillage(s)}
                163->s.play(2)
            }
            return
        }
        if(id==164){unpack();return}
        if(id in 165..167){renderer?.greet(id-165);return}
        if(id==169){Desk.openVillage(s);return}
        if(id==150 || (display && id==151)){Desk.openVillage(s);return}
        if(id==151){leave();s.play(4);return}
        if(display){
            if(id==158){renderer?.toggleTower();return}
            if(plan.items.getOrNull(id-120)?.kind==Supply.CLOCK)renderer?.ringTower(id-120)
            return
        }
        when(id){
            in 120 until 120+MAX_BUILDINGS->select(id-120)
            152->turn()
            153->resize(-1)
            154->resize(1)
            155->undo()
            156->speed()
            157->redo()
        }
    }
    fun begin(id:Int):Boolean {
        if(display || scaling || id-120 !in plan.items.indices)return false
        selected=id-120;original=item;preview=original
        return true
    }
    fun drag(delta:Vector3){
        val origin=original?:return
        // Vertical ray drags project away from the viewer on the horizontal snow mat.
        val x=origin.at.x+delta.x/monitorScale
        val z=origin.at.z+(delta.z-delta.y*.98f)/monitorScale
        if(x.isFinite() && z.isFinite())preview=origin.moved(GroundPoint(x,z))
    }
    fun finish(commit:Boolean){
        val p=preview
        cancel()
        if(commit && p!=null)change(plan.withItem(p,selected))
    }
    fun cancel(){original=null;preview=null;scaling=false}
    fun dualPinch(engaged:Boolean,fraction:Float,released:Boolean){
        if(!active || display || item==null || s.dragging>=0 || Desk.visible){if(scaling)cancel();return}
        if(engaged){
            if(!scaling){original=item;scaling=true}
            val old=original?:return
            val next=old.copy(step=(old.step+((fraction-.5f)*6).roundToInt()).coerceIn(0,5))
            preview=next.moved(next.at)
        }else if(scaling)finish(released)
    }
    fun render(t:Float,dt:Float,x:Float,y:Float,z:Float,h:Float){
        if(visit>=0f && !Desk.visible){
            val old=visit
            visit=(visit+dt).coerceAtMost(11f)
            if(old<4f && visit>=4f)s.play(9)
            if(old<9f && visit>=9f){giftReady=true;s.play(11)}
        }
        monitorScale=h
        renderer?.frame(t,dt,x,y,z,h,if(sampleRide)sample else plan,selected,preview,display,if(t<statusUntil)message else "")
    }
}
