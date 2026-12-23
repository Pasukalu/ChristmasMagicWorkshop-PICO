package studio.northwindow.workshop.content

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.runtime.mutableStateListOf
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.resource.*
import com.pico.spatial.core.math.Vector3
import kotlin.math.*

internal data class Branch(val tier:Int,val angle:Float){
    val radius get()=.68f-.06f*tier
    val height get()=.20f+.196f*tier
    val x get()=radius*sin(angle)
    val z get()=radius*cos(angle)
    fun drop(dx:Float,dy:Float,dz:Float):Branch{
        val level=(tier+(dy/.196f).roundToInt()).coerceIn(0,7)
        val r=Branch(level,angle).radius
        if(abs(dx)+abs(dz)<.015f)return Branch(level,angle)
        val a=if(abs(dz)>.08f) atan2(x+dx,z+dz)
            else asin(((x+dx)/r).coerceIn(-.99f,.99f)).let{if(z<0) PI.toFloat()-it else it}
        return Branch(level,a)
    }
}

internal class TreeCharms(private val s:Studio,private val fir:Entity){
    private val mats=List(6){s.art.material(unique="icing$it")}
    private val maps=arrayOfNulls<TextureResource>(6)
    val used=mutableStateListOf(false,false,false,false,false)
    private val nodes=List(5){i->
        val g=s.group(fir)
        g.enabled=false
        s.art.model("biscuit",g)
        s.art.model("icing",g,mat=mats[i])
        s.art.model("spark",g,"halo",BlendingMode.ADD).move(0f,0f,-.025f).size(.37f)
        s.hit(g,90+i,.24f,.27f,.05f)
        g
    }
    private fun key(i:Int)="charm.${s.slot}.$i"
    fun read(i:Int)=decodeInk(s.prefs.getString(key(i),"").orEmpty())
    private fun branch(i:Int)=Branch(s.prefs.getInt(key(i)+"y",i+1).coerceIn(0,7),
        s.prefs.getFloat(key(i)+"a",listOf(-.83f,.69f,-.22f,-.94f,.35f)[i]))
    private fun place(i:Int,b:Branch){
        nodes[i].move(b.x,b.height,b.z).rotate(yaw=b.angle*57.29578f)
    }
    private var start=Branch(0,0f)
    private var target=start
    fun begin(i:Int){start=branch(i);target=start}
    fun drag(i:Int,delta:Vector3){
        val d=fir.convertPositionFrom(delta,s.root)-fir.convertPositionFrom(Vector3.ZERO,s.root)
        target=start.drop(d.x,d.y,d.z)
        place(i,target)
    }
    fun end(i:Int,commit:Boolean){
        if(commit){
            s.prefs.edit().putInt(key(i)+"y",target.tier).putFloat(key(i)+"a",target.angle).apply()
            s.play(2)
        }else place(i,start)
    }
    fun save(i:Int,ink:Ink){
        if(s.preview)return
        val e=s.prefs.edit()
        if(ink.isEmpty())e.remove(key(i)).remove(key(i)+"y").remove(key(i)+"a")
        else e.putString(key(i),encodeInk(ink))
        e.apply()
        render(i);s.play(2)
    }
    private var loaded=-1
    fun reload(){
        if(loaded==s.slot)return
        loaded=s.slot
        repeat(5){render(it)}
        renderSeal()
    }
    fun refreshMail(){render(0);renderSeal()}
    private fun renderSeal(){
        if(s.seal.isNotEmpty())paintIcing(5,s.seal)
    }
    private fun render(i:Int){
        val lines=read(i)
        used[i]=lines.isNotEmpty()
        nodes[i].enabled=used[i]
        if(!used[i])return
        place(i,branch(i))
        paintIcing(i,lines)
    }
    private fun paintIcing(i:Int,lines:Ink){
        val bitmap=Bitmap.createBitmap(384,384,Bitmap.Config.ARGB_8888)
        val canvas=Canvas(bitmap)
        canvas.drawColor(0xffb05222.toInt())
        val paint=Paint(1).apply {strokeCap=Paint.Cap.ROUND}
        for(pass in 0..1){
            paint.color=if(pass==0)0xff803311.toInt() else 0xfffff4cd.toInt()
            paint.strokeWidth=if(pass==0)19f else 12f
            for(line in lines)for((n,p) in line.withIndex()){
                val q=line[maxOf(0,n-1)]
                val x=18+348*p.x;val y=18+348*p.y
                if(n==0)canvas.drawCircle(x,y,paint.strokeWidth/2,paint)
                else canvas.drawLine(18+348*q.x,18+348*q.y,x,y,paint)
            }
        }
        val next=TextureResource.create(bitmap)
        next.toGlobal()
        mats[i].setBaseColorTexture(next)
        maps[i]?.close();maps[i]=next
    }
    fun stamp(parent:Entity){s.art.model("biscuit",parent);s.art.model("icing",parent,mat=mats[5])}
    fun close(){maps.forEach{it?.close()}}
}
