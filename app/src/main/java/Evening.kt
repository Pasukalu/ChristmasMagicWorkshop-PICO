package studio.northwindow.workshop.content

import androidx.compose.runtime.*
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.core.math.Color4
import kotlin.math.*

/** Local sky ornaments. No change to passthrough or system brightness. */
internal class Evening(private val s:Studio){
    private val key get()="mood.${s.slot}"
    private fun choice()=LightScene.entries.firstOrNull{it.name==s.prefs.getString(key,null)}
        ?:if(s.hasChapter(16) || s.w.aurora)LightScene.AURORA else LightScene.EVE
    var mood by mutableStateOf(choice())
        private set
    var resting by mutableStateOf(false)
        private set
    var lightMode by mutableStateOf(s.prefs.getBoolean("lowEffects",false))
        private set
    var snow by mutableStateOf(s.prefs.getBoolean("snow.${s.slot}",true))
        private set
    private var lastTap=-10f
    private var began=0f
    private var nextChime=0f
    private val art=s.art
    private val sky=s.group()
    private val returnLabel=StageLabel(s,s.story,115,0f,.32f,-1.14f,1.04f).also{it.show("")}
    fun close(){returnLabel.close()}
    private val sun=art.model("sundial",sky)
    private val moon=art.model("moon",sky)
    private val haloMat=art.material("halo",BlendingMode.ADD,"sky-halo")
    private val halo=art.model("spark",sky,mat=haloMat)
    private val cloudMat=art.material(blend=BlendingMode.FADE,unique="cloud").apply{setOpacity(.34f)}
    private val smoke=List(5){art.model("wisp",sky,mat=cloudMat)}
    private val stars=List(19){art.model("glitter",sky)}
    private val lampMat=art.material("halo",BlendingMode.ADD,"evening-window")
    private val glow=art.model("spark",sky,mat=lampMat)
    private var lastMood:LightScene?=null
    val sleepingTime get()=if(resting)s.t-began else 0f
    val fly get()=if(resting)sin(PI.toFloat()*((sleepingTime%28f)/8f).coerceIn(0f,1f)).coerceAtLeast(0f) else 0f
    val budget get()=resting || lightMode
    val flakeCount get()=if(!snow)0 else when(mood){
        LightScene.DAY->22
        LightScene.DUSK->34
        LightScene.EVE->56
        LightScene.AURORA->80
    }.coerceAtMost(if(budget)30 else 80)
    fun sync(){
        s.w.aurora=mood==LightScene.AURORA
        s.w.snow=snow
    }
    fun reload(){
        resting=false;mood=choice()
        snow=s.prefs.getBoolean("snow.${s.slot}",true)
        sync()
    }
    fun light(scene:LightScene,save:Boolean=true){
        mood=scene;sync()
        if(save && !s.preview)s.prefs.edit().putString(key,scene.name).apply()
        s.refresh()
    }
    fun setWeather(on:Boolean){
        snow=on;s.w.snow=on
        if(!s.preview)s.prefs.edit().putBoolean("snow.${s.slot}",on).apply()
        s.refresh()
    }
    fun performance(){
        lightMode=!lightMode;s.prefs.edit().putBoolean("lowEffects",lightMode).apply()
    }
    fun start(){
        if(s.preview || !s.hasChapter(16) || s.waitPermission || s.floor.scanning)return
        s.night.pause()
        s.end(false);s.closeStockingReply();s.spells.writing=false;s.spells.cancelInput()
        s.village.leave()
        if(!s.expanded)s.act(10)
        resting=true;began=s.t;lastTap=-10f;nextChime=s.t+24f
        s.setClean(true);s.suppress=s.t+.4f
        s.play(4,.85f)
    }
    fun tap(id:Int){
        if(id==115 || s.t-lastTap<.72f){
            resting=false;lastTap=-10f;s.setClean(false);s.suppress=s.t+.25f;s.play(4)
        }else lastTap=s.t
    }
    fun frame(t:Float,k:Float,cx:Float,floor:Float,cz:Float,h:Float,visible:Boolean){
        returnLabel.show(if(resting && t-lastTap<18f)"退出陪伴" else "",true)
        val on=visible && k>.79f && s.stockingReply==null && !s.north.finale
        if(sky.selfEnabled!=on)sky.enabled=on
        if(!on)return
        val scene=if(s.night.finale)when(s.night.game.choice){
            NightWish.PEACE->LightScene.EVE
            NightWish.HOME->LightScene.DUSK
            else->LightScene.AURORA
        } else mood
        if(scene!=lastMood){
            lastMood=scene
            val colour=when(scene){
                LightScene.DAY->Color4(1f,.93f,.73f,1f)
                LightScene.DUSK->Color4(1f,.41f,.12f,1f)
                LightScene.EVE->Color4(.55f,.76f,1f,1f)
                LightScene.AURORA->Color4(.16f,1f,.79f,1f)
            }
            haloMat.setBaseColor(colour)
            lampMat.setBaseColor(if(scene==LightScene.DAY)Color4(.75f,.87f,1f,1f) else Color4(1f,.52f,.23f,1f))
        }
        val day=scene==LightScene.DAY || scene==LightScene.DUSK
        val warm=scene==LightScene.DUSK
        val height=floor+(if(warm)1.62f else 2.17f)*h
        val px=cx+1.22f*h
        val py=height+h*.04f*sin(.58f*t)
        val pz=cz-.59f*h
        sun.enabled=day;moon.enabled=!day
        (if(day)sun else moon).move(px,py,pz).size(1.22f*h)
            .rotate(roll=if(day)t*4 else -14f+3f*sin(t*.68f))
        halo.move(px,py,pz-.015f).size(h*(if(warm)7.8f else 4.6f))
        glow.enabled=warm || resting
        if(glow.selfEnabled)glow.move(cx-1.21f*h,floor+.162f*h,cz+.639f*h).size(h*(2.56f+.29f*sin(t*2f)))
        smoke.forEachIndexed{i,e->
            val u=(t*.19f+i*.20f)%1
            e.enabled=s.hasChapter(4) && (!day || warm) && (!budget || i%2==0)
            if(e.selfEnabled)e.move(cx+h*(-1.19f-.13f*u+.04f*sin(u*8)),floor+h*(.32f+.53f*u),cz+h*.51f)
                .size(h*(.36f+.72f*u)*sin(u*PI.toFloat())).rotate(roll=u*65f)
        }
        stars.forEachIndexed{i,e->
            val a=i*2.4f+t*.04f
            e.enabled=!day && (!budget || i<9)
            if(e.selfEnabled)e.move(cx+1.48f*h*cos(a),floor+h*(1.2f+.97f*(.5f+.5f*sin(i*1.67f+t*.19f))),
                cz-.68f*h+.1f*h*sin(a)).size(h*(.78f+.57f*sin(i+t*1.32f))).rotate(roll=t*26f+i*28f)
        }
        if(resting && t>nextChime){
            nextChime=t+35f
            if(!lightMode)s.playSpatial(7,Vector3(cx+h,floor+.3f*h,cz))
        }
    }
}
