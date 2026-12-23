package studio.northwindow.workshop.content

import com.pico.spatial.core.ecs.resource.TextureResource

internal class ReplyCard(private val s:Studio) {
    private var letterTex:TextureResource?=null
    fun close(){letterTex?.close()}
    fun print(bodyText:String,story:Boolean=false,archived:Ink?=null){
        val bmp=android.graphics.Bitmap.createBitmap(1024,560,android.graphics.Bitmap.Config.ARGB_8888)
        val c=android.graphics.Canvas(bmp)
        c.drawColor(0xffffefd2.toInt())
        val p=android.graphics.Paint(1)
        // Warm parchment double gold frame
        p.style=android.graphics.Paint.Style.STROKE
        p.color=0xffc2883a.toInt();p.strokeWidth=10f
        c.drawRoundRect(18f,18f,1006f,542f,34f,34f,p)
        p.color=0xffe4b869.toInt();p.strokeWidth=3f
        c.drawRoundRect(34f,34f,990f,526f,24f,24f,p)
        // Crimson wax seal emblem on top-right
        p.style=android.graphics.Paint.Style.FILL
        p.color=0xffa8242b.toInt()
        c.drawCircle(912f,98f,42f,p)
        p.color=0xffffdf9a.toInt();p.textSize=36f;p.textAlign=android.graphics.Paint.Align.CENTER
        p.typeface=android.graphics.Typeface.DEFAULT_BOLD
        val mark=archived?:if(s.hasChapter(16))s.seal else emptyList()
        if(mark.isEmpty())c.drawText("铃",912f,111f,p) else{
            p.strokeWidth=4.5f;p.strokeCap=android.graphics.Paint.Cap.ROUND
            for(stroke in mark)for((i,q) in stroke.withIndex()){
                val a=stroke[maxOf(0,i-1)]
                if(i==0)c.drawCircle(884+56*q.x,70+56*q.y,2.3f,p)
                else c.drawLine(884+56*a.x,70+56*a.y,884+56*q.x,70+56*q.y,p)
            }
        }
        // Header
        p.textAlign=android.graphics.Paint.Align.LEFT
        p.color=0xff9c5d1e.toInt();p.textSize=34f
        c.drawText(if(story)"北极星邮局  ·  来自「铃铛」" else "圣诞袜里的回信  ·  来自「铃铛」",68f,105f,p)
        // Wrapped message lines (large crisp readable typography for MR & vertical video)
        p.color=0xff5c1a24.toInt();p.textSize=44f
        val maxChars=18
        var start=0;var row=0
        while(start<bodyText.length && row<4){
            var end=minOf(bodyText.length,start+maxChars)
            if(end<bodyText.length && bodyText[end] in "，。！？、」")end++
            c.drawText(bodyText.substring(start,end),68f,210f+row*68f,p)
            start=end;row++
        }
        // Subtle footer instruction
        p.typeface=android.graphics.Typeface.DEFAULT
        p.color=0xff8f6942.toInt();p.textSize=27f
        c.drawText(if(story)"轻点信笺收好" else "轻点再读一封    ·    双击收好信笺",68f,492f,p)
        val tex=TextureResource.create(bmp).also { it.toGlobal() }
        s.letterMat.setBaseColorTexture(tex)
        letterTex?.close();letterTex=tex
    }
}
