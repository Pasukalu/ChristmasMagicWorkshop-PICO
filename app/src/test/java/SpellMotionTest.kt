package studio.northwindow.workshop.content

import org.junit.Test
import org.junit.Assert.*
import kotlin.math.*

class SpellMotionTest {
    private fun path(star:Boolean):List<Vertex>{
        fun point(a:Double)=Vertex(.15f*cos(a).toFloat(),.12f*sin(a).toFloat(),-.6f)
        return if(!star)(0..64).map{point(it*PI/32)} else (0..60).map{
            val i=it/12;val t=(it%12)/12f
            val a=point(i*4*PI/5+PI/2)
            val b=point((i+1)*4*PI/5+PI/2)
            Vertex(a.x+(b.x-a.x)*t,a.y+(b.y-a.y)*t,-.6f)
        }
    }
    @Test fun recognisesBothHandsAndPatterns(){
        for(star in listOf(true,false)){
            val p=path(star)
            val expected=if(star)Spell.COMET else Spell.RING
            assertEquals(expected,glyph(p))
            assertEquals(expected,glyph(p.reversed()))
            assertNull(glyph(p.take(32)))
            val pen=AirPen()
            p.forEach{assertNull(pen.sample(it,.015f))}
            val result=List(30){pen.sample(null,.015f)}.filterNotNull()
            assertEquals(listOf(expected),result)
        }
        assertNull(glyph(List(30){Vertex(it*.01f,.08f,0f)}))
    }
    @Test fun shakeAcrossRefreshRates(){
        for(hz in listOf(30,60,72,90,120)){
            val gate=ShakeDetector()
            val dt=1f/hz
            fun run(amp:Float)=(0..hz).count{gate.sample(amp*sin(it*dt*13f),dt)}
            assertEquals(0,run(.014f))
            gate.sample(null,dt)
            assertEquals(1,run(.105f))
            assertEquals(0,run(.105f))
        }
        val gate=ShakeDetector()
        repeat(60){assertFalse(gate.sample(if(it%2==0)-.4f else .4f,.02f))}
    }
    @Test fun fistRequiresRealRelease(){
        val f=FistBurst()
        repeat(20){assertFalse(f.sample(.08f,.02f))}
        f.sample(null,.02f)
        assertFalse(f.sample(.165f,.02f))
        repeat(20){f.sample(.075f,.02f)}
        assertTrue(f.sample(.165f,.02f))
        assertFalse(f.sample(.165f,.02f))
    }
}
