package studio.northwindow.workshop.content

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import com.pico.spatial.core.ecs.resource.TextureResource

internal class PostGuide(private val s:Studio){
    private val mat=s.art.material(unique="mailguide")
    private val board=s.art.model("plaque",s.story,mat=mat).move(0f,.395f,-1.16f).size(1.36f)
    private val target=s.group().move(0f,.395f,-1.16f)
    private var tex:TextureResource?=null
    private var last=""
    init{s.hit(target,99,.52f,.118f,.045f)}
    fun update(show:Boolean){
        board.enabled=show;target.enabled=show
        if(!show)return
        val line=s.instruction
        val title=s.chapterTitle
        if(last==title+line)return
        last=title+line
        val bmp=Bitmap.createBitmap(1024,224,Bitmap.Config.ARGB_8888)
        val c=Canvas(bmp)
        c.drawColor(0xff103936.toInt())
        val p=Paint(1).apply{color=0xffeec783.toInt();style=Paint.Style.STROKE;strokeWidth=5f}
        c.drawRoundRect(12f,12f,1012f,212f,24f,24f,p)
        p.style=Paint.Style.FILL;p.textAlign=Paint.Align.CENTER;p.textSize=36f
        c.drawText(title,512f,76f,p)
        p.color=0xfffff2cf.toInt();p.textSize=54f
        if(p.measureText(line)>946)p.textSize*=946/p.measureText(line)
        c.drawText(line,512f,157f,p)
        val next=TextureResource.create(bmp);next.toGlobal()
        mat.setBaseColorTexture(next);tex?.close();tex=next
    }
    fun close(){tex?.close()}
}
