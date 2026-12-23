package studio.northwindow.workshop.content

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*
import kotlin.random.Random

class SafetyTest {
    @Test fun lampSeparationIncludingSeamAndSameBearing() {
        val gen=Random(141)
        for(n in 1..6)repeat(500){ trial->
            val lamps=List(n){
                val a=when(trial%4){
                    0->0f
                    1->PI.toFloat()+gen.nextFloat()*.01f
                    2->gen.nextFloat()*.3f
                    else->gen.nextFloat()*6.28f
                }
                val r=gen.nextFloat()*5f
                r*sin(a) to r*cos(a)
            }
            val layout=pocketMap(lamps)
            assertEquals(n,layout.size)
            layout.forEachIndexed { i,(x,z)->
                assertTrue(hypot(x,z) in .2309f.. .2671f)
                for(j in 0 until i)assertTrue(hypot(x-layout[j].first,z-layout[j].second)>.22f)
            }
        }
        val direct=pocketMap(listOf(0f to -.2f, 2f to 0f))
        assertTrue(direct[0].second<0 && direct[1].first>0)
        assertTrue(abs(direct[0].second)<direct[1].first)
    }
    @Test fun automaticModeRejectsFloorAtYourFeet(){
        assertFalse(Site(0f,-1.05f,.30f).inView(1.65f))
        assertTrue(Site(0f,-3f,1f).inView(1.6f))
        assertTrue(Site(.1f,-1.35f,.27f,true).inView(.63f))
        assertFalse(Site(1.3f,-1.45f,.3f).inView(.42f))
        assertFalse(Site(0f,-1.35f,.3f).inView(Float.NaN))
    }
    @Test fun oldLetterMigratesAndNeverTracksEdits() {
        val first=encodeInk(listOf(listOf(PenPoint(.1f,.8f))))
        val later=encodeInk(listOf(listOf(PenPoint(.2f,.7f))))
        assertEquals(first,sealedInk(true,null,first))
        assertEquals(first,sealedInk(true,first,later))
        assertEquals(first,sealedInk(true,first,null))
        assertNull(sealedInk(false,first,later))
        assertNull(sealedInk(true,"?",""))
    }
    @Test fun miniatureSnowmanUsesSweptDistanceAtDeskScale() {
        val origin=Vertex(0f,0f,0f)
        assertTrue(snowmanHit(Vertex(.0f,.05f,.3f),Vertex(.0f,.05f,-.3f),origin,.16f))
        assertFalse(snowmanHit(Vertex(.0f,.33f,.3f),Vertex(.0f,.33f,-.3f),origin,.16f))
        assertFalse(snowmanHit(Vertex(.4f,0f,0f),Vertex(.4f,0f,0f),origin,1f))
    }
    @Test fun boundingRadiusStaysOnDeskEvenAfterDisplacement() {
        for(x in -30..30)for(z in -30..30){
            val (a,b)=bellBounds(x*.1f,z*.1f,true)
            assertTrue(abs(a)+.50f<=1.58f && abs(b)+.50f<=.94f)
        }
        assertNull(computeWallSpot(listOf(Vertex(0f,0f,0f)),emptyList(),null,1.5f,false))
        assertNull(SnowMap().chooseTable(0f,.08f))
    }
}
