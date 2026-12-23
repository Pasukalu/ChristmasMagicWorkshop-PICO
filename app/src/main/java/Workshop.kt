package studio.northwindow.workshop.content

enum class Piece { HOUSE, TREE, LIGHT, GIFT, TRAIN }
data class Ornament(val piece: Piece, val turns: Int=0, val scale: Int=1)

class Workshop {
    val cells = arrayOfNulls<Ornament>(7)
    var order=0
        private set
    var snow=false
    var aurora=false
    var music=1
    var awakened=false
    var inscription=0
    private fun count(p:Piece)=cells.count { it?.piece==p }
    fun place(i:Int,p:Piece?) {
        if(p==Piece.TRAIN) cells.indices.filter { cells[it]?.piece==p }.forEach { cells[it]=null }
        cells[i]=p?.let { Ornament(it) }
    }
    fun swap(a:Int,b:Int) {
        val old=cells[a]
        cells[a]=cells[b]
        cells[b]=old
    }
    fun adjust(i:Int,resize:Boolean) {
        val c=cells[i]?:return
        cells[i]=if(resize)c.copy(scale=(c.scale+1)%3) else c.copy(turns=(c.turns+1)%8)
    }
    fun ready():Boolean {
        val home=count(Piece.HOUSE)>0
        val train=count(Piece.TRAIN)>0
        return when(order) {
            0 -> home && snow
            1 -> home && train && awakened
            2 -> count(Piece.LIGHT)>=3
            3 -> aurora && music!=0 && home
            4 -> home && count(Piece.GIFT)>0 && count(Piece.TREE)>0
            5 -> Piece.entries.all { count(it)>0 } && snow && aurora && music!=0 && awakened
            else -> false
        }
    }
    fun deliver():Boolean {
        if(!ready()) return false
        order++
        if(order<6) {
            cells.fill(null)
            snow=false
            aurora=false
            awakened=false
        }
        return true
    }
    fun pack()=listOf(order,snow.compareTo(false),aurora.compareTo(false),music,awakened.compareTo(false),inscription)
        .plus(cells.map { if(it==null) -1 else it.piece.ordinal*24+it.turns*3+it.scale }).joinToString(",")
    companion object {
        fun read(raw:String?):Workshop=runCatching {
            val v=raw!!.split(",").map { it.toInt() }
            require(v.size==13 && v[0] in 0..6 && v[3] in 0..2 && v[5] in 0..3)
            Workshop().apply {
                order=v[0];snow=v[1]==1;aurora=v[2]==1;music=v[3];awakened=v[4]==1;inscription=v[5]
                for(i in cells.indices) {
                    val n=v[i+6]
                    if(n>=0) cells[i]=Ornament(Piece.entries[n/24],n%24/3,n%3)
                }
            }
        }.getOrElse { Workshop() }
    }
}
