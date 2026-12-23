package studio.northwindow.workshop.content

/** Track names match the five 48 kHz masters supplied by the author. */
internal enum class Cue(val file:String,val title:String,val seconds:Int,val gain:Float=1f) {
    NOEL("ost_letter.wav","Music Box Noel",120),
    PAPER("ost_icing.wav","Paper Star",80,.98f),
    TRAIN("ost_train.wav","Toy Train Loop",40,.94f),
    STAR("ost_star.wav","First Light",37,1.07f),
    LETTER("ost_reply.wav","Winter Letter",95,.97f),
    BELL("ost_bell_motif.ogg","铃铛的旋律",0),
    VILLAGE("ost_main_theme.ogg","雪村旧曲",0);
    val time get()=if(seconds==0)"原版" else "${seconds/60}:${(seconds%60).toString().padStart(2,'0')}"
    companion object { val album=entries.take(5) }
}

internal fun chooseCue(manual:Cue?,muted:Boolean,celebrating:Boolean,reading:Boolean,
                       drawing:Boolean,train:Boolean,quiet:Boolean):Cue? = when {
    muted->null
    manual!=null->manual
    celebrating->Cue.STAR
    reading->Cue.LETTER
    drawing->Cue.PAPER
    quiet->Cue.LETTER
    train->Cue.TRAIN
    else->Cue.NOEL
}

/** Decouple frame cadence for companion mode from the host display rate. */
internal class AmbientClock {
    private var pending=0f
    fun accumulate(dt:Float,limited:Boolean):Float {
        pending+=dt.coerceIn(0f,.06f)
        if(limited && pending<1f/30f-.00001f)return 0f
        return pending.also{pending=0f}
    }
}

internal enum class LightScene(val label:String,val description:String) {
    DAY("白昼","一轮金色的小太阳，雪花稀疏。"),
    DUSK("黄昏","琥珀灯光和缓缓升起的炊烟。"),
    EVE("平安夜","月牙、星光和雪村的暖灯。"),
    AURORA("极光","蓝绿极光掠过树梢，雪花在星空里飞舞。")
}
