package studio.northwindow.workshop.content

import android.content.Context
import android.content.pm.PackageManager
import com.pico.spatial.tracking.DataProvider
import com.pico.spatial.tracking.hand.*
import com.pico.spatial.core.math.Vector3
import kotlin.math.sqrt

internal const val HAND_PERMISSION="com.picovr.permission.HAND_TRACKING"
internal fun Context.authorized()=checkSelfPermission(HAND_PERMISSION)==PackageManager.PERMISSION_GRANTED

internal class Hands {
    private var source:HandTrackingProvider?=null
    private var retryAt=0L
    val fallback:String? get(){
        val provider=source?:return "追踪暂不可用，可点按"
        return runCatching {
            when(provider.supportState){
                DataProvider.SupportState.DEVICE_NOT_SUPPORTED->"设备未提供手势，请点按"
                DataProvider.SupportState.NOT_IN_FULL_SPACE->"当前视图请使用点按"
                DataProvider.SupportState.WITHOUT_PERMISSION->"等待系统授权，可点按"
                else->if(provider.state==DataProvider.State.STARTED)null else "追踪准备中，可点按"
            }
        }.getOrDefault("追踪暂不可用，可点按")
    }
    val spread=Spread()
    var available=false
        private set
    var tracking=false
        private set
    private var last:HandTrackingData?=null
    private var stale=0f
    fun enable(on:Boolean) {
        if(!on){
            runCatching {source?.stop()}
            retryAt=0L
            suspendInput();source=null;cast=null;perch=null;leftPalm=null;rightPalm=null;wandTip=null;wishCup=null;clap=false;gust=null
            last=null;stale=0f;spread.reset();leftWave.reset();rightWave.reset();clapTracker.reset();available=false;tracking=false
            return
        }
        if(source==null && android.os.SystemClock.elapsedRealtime()>=retryAt){
            retryAt=android.os.SystemClock.elapsedRealtime()+10000L
            source=runCatching {
                HandTrackingProvider().also{
                    if(it.supportState!=DataProvider.SupportState.DEVICE_NOT_SUPPORTED)it.start()
                }
            }.getOrNull()
        }
    }
    private fun distance(a:Vector3,b:Vector3):Float {
        val x=a.x-b.x;val y=a.y-b.y;val z=a.z-b.z
        return sqrt(x*x+y*y+z*z)
    }
    private fun Vector3.toVertex()=Vertex(x,y,z)
    private fun point(p:HandPinch?,pose:HandPose?):Pair<Vector3,Float>? {
        if(p!=null && p.isReady)return p.pinchPose.position to p.pinchValue
        val joints=pose?.handJoints?:return null
        val a=joints.firstOrNull {it.index==HandJoint.Index.THUMB_TIP}?.position?:return null
        val b=joints.firstOrNull {it.index==HandJoint.Index.INDEX_TIP}?.position?:return null
        return b to ((.047f-distance(a,b))/.031f).coerceIn(0f,1f)
    }
    var perch:Vector3?=null
    var leftPalm:Vector3?=null
    var rightPalm:Vector3?=null
    var wandTip:Vector3?=null
    var wishCup:Vector3?=null
    var clap:Boolean=false
    var cast:Vector3?=null
    var gust:SnowGust?=null
    private val leftWave=WaveTracker()
    private val rightWave=WaveTracker()
    private val clapTracker=ClapTracker()
    private val gate=IntentGate()
    var release=false
    var paired=false
    var launch:SnowGust?=null
    private var grip:Vector3?=null
    private var velocity=Vector3.ZERO
    private var throwReady=false
    val holding get()=if(throwReady)grip else null
    fun suspendInput(){
        grip=null;velocity=Vector3.ZERO;throwReady=false;launch=null;release=false;paired=false;held=0f;pinched=false
        gust=null;cast=null;clap=false;wishCup=null;leftPalm=null;rightPalm=null;wandTip=null
        burst=null;burstGate.reset();gate.reset();spread.reset();leftWave.reset();rightWave.reset();clapTracker.reset()
    }
    private val burstGate=FistBurst()
    var burst:Vector3?=null
        private set
    private fun fist(pose:HandPose?,dt:Float):Vector3?{
        val joints=pose?.handJoints
        fun get(i:HandJoint.Index)=joints?.firstOrNull{it.index==i}?.position
        val wrist=get(HandJoint.Index.WRIST)
        val tip=get(HandJoint.Index.MIDDLE_TIP)
        val little=get(HandJoint.Index.LITTLE_TIP)
        val length=if(wrist==null || tip==null || little==null)null else
            (distance(tip,wrist)+distance(little,wrist))*.5f
        return if(burstGate.sample(length,dt))get(HandJoint.Index.PALM) else null
    }
    private var pinched=false
    private var held=0f
    private fun openHand(pose:HandPose?):Vector3?{
        val joints=pose?.handJoints?:return null
        fun pos(i:HandJoint.Index)=joints.firstOrNull {it.index==i}?.position
        val palm=pos(HandJoint.Index.PALM)?:return null
        val wrist=pos(HandJoint.Index.WRIST)?:return null
        val middle=pos(HandJoint.Index.MIDDLE_TIP)?:return null
        if(distance(middle,wrist)<.125f)return null
        return palm
    }
    private fun palm(pose:HandPose?,left:Boolean):Vector3?{
        val joints=pose?.handJoints?:return null
        fun pos(i:HandJoint.Index)=joints.firstOrNull {it.index==i}?.position
        val palm=pos(HandJoint.Index.PALM)?:return null
        val wrist=pos(HandJoint.Index.WRIST)?:return null
        val index=pos(HandJoint.Index.INDEX_TIP)?:return null
        val middle=pos(HandJoint.Index.MIDDLE_TIP)?:return null
        val little=pos(HandJoint.Index.LITTLE_TIP)?:return null
        if(!palmUp(wrist.toVertex(),index.toVertex(),middle.toVertex(),little.toVertex(),left))return null
        return palm
    }
    fun frame(open:Boolean,dt:Float,editing:Boolean=false):Boolean? {
        val data=runCatching {source?.latestData}.getOrNull()
        if(data==null || data===last)stale+=dt else {last=data;stale=0f}
        available=data!=null && stale<.24f
        val a=if(available) point(data?.leftPinch,data?.left) else null
        val b=if(available) point(data?.rightPinch,data?.right) else null
        cast=null;gust=null
        val one=a?.takeIf {it.second>.8f}?:b?.takeIf {it.second>.8f}
        if(one==null){held=0f;pinched=false}
        else if(!pinched){
            held+=dt
            if(held>.16f && !spread.engaged && (a?.second?:0f)+(b?.second?:0f)<1.27f){
                cast=one.first;pinched=true
            }
        }
        val canOpen=available && one==null && !spread.engaged
        leftPalm=if(canOpen)palm(data?.left,true) else null
        rightPalm=if(canOpen)palm(data?.right,false) else null
        perch=leftPalm?:rightPalm
        val lOpen=if(canOpen && (a?.second?:0f)<.45f)openHand(data?.left) else null
        val rOpen=if(canOpen && (b?.second?:0f)<.45f)openHand(data?.right) else null
        val both=lOpen!=null && rOpen!=null
        burst=fist(if(!available || both || spread.engaged)null else data?.right?:data?.left,dt)
        clap=clapTracker.sample(lOpen?.toVertex(),rOpen?.toVertex(),canOpen,dt)
        paired=both && !clap && leftPalm!=null && rightPalm!=null
        wishCup=gate.cup(lOpen?.toVertex(),rOpen?.toVertex(),leftPalm!=null && rightPalm!=null,clap,dt)?.let{Vector3(it.x,it.y,it.z)}
        release=gate.opening
        launch=null
        if(one!=null && !spread.engaged && !((a?.second?:0f)>.45f && (b?.second?:0f)>.45f)){
            val v=one.first
            grip?.let{p->
                val d=(v-p)
                if(dt>.001f && distance(p,v)<.18f)
                    velocity=Vector3(d.x/dt*.6f+velocity.x*.4f,d.y/dt*.6f+velocity.y*.4f,d.z/dt*.6f+velocity.z*.4f)
            }
            grip=v
            if(cast!=null)throwReady=true
        }else{
            val p=grip
            if(p!=null && throwReady && canOpen && !both && (lOpen!=null || rOpen!=null) && distance(velocity,Vector3.ZERO)>1.18f)
                launch=SnowGust(p.toVertex(),velocity.toVertex(),1f)
            grip=null;velocity=Vector3.ZERO;throwReady=false
        }
        if(both || clap){leftWave.reset();rightWave.reset();leftPalm=null;rightPalm=null}
        wandTip=if(available && !both && one==null){
            data?.right?.handJoints?.firstOrNull{it.index==HandJoint.Index.INDEX_TIP}?.position
                ?:data?.left?.handJoints?.firstOrNull{it.index==HandJoint.Index.INDEX_TIP}?.position
        }else null
        val lg=if(both)null else leftWave.sample(lOpen?.toVertex(),lOpen!=null,dt)
        val rg=if(both)null else rightWave.sample(rOpen?.toVertex(),rOpen!=null,dt)
        gust=if(both || clap || launch!=null)null else lg?:rg
        tracking=a!=null && b!=null
        if(a==null || b==null)return spread.sample(null,0f,open,dt,editing)
        return spread.sample(distance(a.first,b.first),minOf(a.second,b.second),open,dt,editing)
    }
}
