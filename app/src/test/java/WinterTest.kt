package studio.northwindow.workshop.content

import org.junit.Assert.*
import org.junit.Test

class WinterTest {
    @Test fun preservesSixDifferentSealsAcrossReplays(){
        val album=SealAlbum(null)
        fun mark(i:Int)=listOf(listOf(PenPoint(i/10f,.5f)))
        repeat(10){album.record(mark(it))}
        assertEquals(6,album.entries.size)
        album.record(mark(7))
        assertEquals(6,album.entries.size)
        assertEquals(mark(7),album.entries.first())
        val old=album.pack()
        val loaded=SealAlbum(old)
        assertEquals(old,loaded.pack())
        loaded.record(emptyList());assertEquals(old,loaded.pack())
        loaded.record(List(100){ List(768){PenPoint(1f,1f)} })
        assertTrue(loaded.entries[0].sumOf{it.size}<=2100)
        assertEquals(loaded.entries,SealAlbum(loaded.pack()).entries)
    }
    @Test fun musicIncludesAllFiveMastersAndHonoursMute(){
        assertEquals(5,Cue.album.map{it.file}.distinct().size)
        assertNull(chooseCue(Cue.STAR,true,true,true,true,true,true))
        assertEquals(Cue.PAPER,chooseCue(Cue.PAPER,false,true,false,false,false,false))
        assertEquals(Cue.NOEL,chooseCue(null,false,false,false,false,false,false))
        assertEquals(Cue.PAPER,chooseCue(null,false,false,false,true,false,false))
        assertEquals(Cue.TRAIN,chooseCue(null,false,false,false,false,true,false))
        assertEquals(Cue.STAR,chooseCue(null,false,true,true,false,false,false))
        assertEquals(Cue.LETTER,chooseCue(null,false,false,true,false,false,false))
        assertEquals(Cue.LETTER,chooseCue(null,false,false,false,false,true,true))
    }
    @Test fun reducedModeRetainsElapsedTime(){
        for(rate in listOf(60,72,90,120)){
            val clock=AmbientClock()
            var count=0;var t=0f
            repeat(30*rate){
                val dt=clock.accumulate(1f/rate,true)
                if(dt>0)count++
                t+=dt
            }
            assertTrue(count in 700..901)
            assertEquals(30f,t,.05f)
            assertTrue(clock.accumulate(.011f,false)>0)
        }
    }
    @Test fun dualPinchScalingReturnsToNeutralAfterLoss(){
        val s=Spread()
        repeat(9){s.sample(.33f,.95f,false,.02f,true)}
        assertEquals(.5f,s.fraction,.01f)
        s.sample(.17f,.9f,false,.02f,true)
        assertEquals(0f,s.fraction,.01f)
        repeat(12){assertNull(s.sample(null,0f,false,.02f,true))}
        assertFalse(s.engaged)
    }
}
