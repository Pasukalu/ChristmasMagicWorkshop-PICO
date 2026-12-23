package studio.northwindow.workshop.content

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.resource.TextureResource

/** Reuse one plate and only upload when its text changes. */
internal class StageLabel(s:Studio,parent:Entity,id:Int,x:Float,y:Float,z:Float,scale:Float) {
    private val mat=s.art.material(unique="label$id")
    private val plate=s.art.model("plaque",parent,mat=mat).move(x,y,z).size(scale)
    private var texture:TextureResource?=null
    private var last=""
    init{s.hit(plate,id,.385f,.088f,.028f)}
    fun show(line:String,accent:Boolean=false){
        plate.enabled=line.isNotEmpty()
        val key="$line/$accent"
        if(line.isEmpty() || last==key)return
        last=key
        val bmp=Bitmap.createBitmap(768,168,Bitmap.Config.ARGB_8888)
        val c=Canvas(bmp)
        c.drawColor(if(accent)0xff9b3434.toInt() else 0xff113937.toInt())
        val p=Paint(1).apply{color=0xffe5b567.toInt();style=Paint.Style.STROKE;strokeWidth=5f}
        c.drawRoundRect(10f,10f,758f,158f,35f,35f,p)
        p.style=Paint.Style.FILL;p.textAlign=Paint.Align.CENTER;p.color=0xffffefd4.toInt();p.textSize=86f
        if(p.measureText(line)>694f)p.textSize*=694f/p.measureText(line)
        c.drawText(line,384f,84f-(p.ascent()+p.descent())*.5f,p)
        val next=TextureResource.create(bmp);next.toGlobal()
        mat.setBaseColorTexture(next);texture?.close();texture=next
    }
    fun close(){texture?.close()}
}
