package studio.northwindow.workshop.content

import kotlin.math.*

internal enum class Kindness(val badge:String) { FEED("一块姜饼"), PAT("最暖的手心"), FETCH("追雪高手"), CARROT("胡萝卜派对") }
internal enum class Costume(val title:String,val hearts:Int) {
    GREEN("松针绿",0), RED("冬莓围巾",2), BOW("蝴蝶结",4), CROWN("极光王冠",7)
}
internal data class Friendship(val hearts:Int=0,val badges:Int=0,val look:Costume=Costume.GREEN,val opened:Boolean=false){
    val available get()=badges==15 && !opened
    fun has(event:Kindness)=badges and (1 shl event.ordinal)!=0
    fun earn(event:Kindness)=copy(hearts=min(12,hearts+if(has(event))1 else 2),badges=badges or (1 shl event.ordinal))
    fun wear(c:Costume)=if(hearts>=c.hearts)copy(look=c) else this
    fun open()=if(available)copy(opened=true) else this
    fun encode()="$hearts,$badges,${look.ordinal},${if(opened)1 else 0}"
    companion object {
        fun read(raw:String?):Friendship {
            val n=raw?.split(",")?.mapNotNull{it.toIntOrNull()}?:return Friendship()
            if(n.size!=4 || n[0] !in 0..12 || n[1] !in 0..15)return Friendship()
            return Friendship(n[0],n[1],opened=n[3]==1 && n[1]==15)
                .wear(Costume.entries.getOrNull(n[2])?:Costume.GREEN)
        }
    }
}

/** Latch contact until the hand actually leaves, so a parked hand cannot farm hearts. */
internal class PetTouch {
    private var elapsed=0f
    private var latched=false
    private var away=0f
    fun reset(){elapsed=0f;latched=false;away=0f}
    fun sample(near:Boolean,dt:Float):Boolean{
        if(!near){
            away+=dt
            if(away>.23f)reset()
            return false
        }
        away=0f
        if(latched)return false
        elapsed+=dt
        if(elapsed<.22f)return false
        latched=true
        return true
    }
}
