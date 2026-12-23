package studio.northwindow.workshop.content

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*
import kotlin.random.Random

class VillagePlanTest {
    @Test fun exampleTrainCanRunAndSave(){
        val v=VillagePlan.example()
        v.items.forEachIndexed{i,b->assertTrue("item $i $b",v.fits(b,i))}
        assertTrue(v.valid());assertEquals(v,VillagePlan.read(v.encode()))
        assertEquals(VillagePlan(),VillagePlan.read(VillagePlan().encode()))
        assertEquals(TRACK_STEPS,loopTemplate(true).size)
    }
    @Test fun drawnRailIsSmoothBoundedAndUniform(){
        val p=listOf(GroundPoint(-4f,-2f),GroundPoint(-1f,1f),GroundPoint(2f,1f),GroundPoint(2f,-1f))
        val loop=railLoop(p)
        assertEquals(TRACK_STEPS,loop.size)
        assertTrue(VillagePlan(track=loop).valid())
        val d=loop.indices.map{loop[it].distance(loop[(it+1)%loop.size])}
        assertTrue(d.max()/d.min()<1.32f)
        assertTrue(railLoop(p.take(3)).isEmpty())
        assertTrue(railLoop(p+GroundPoint(Float.NaN,0f)).isEmpty())
        assertTrue(railLoop(List(6){GroundPoint(it*.25f,0f)}).isEmpty())
    }
    @Test fun historyDoesNotLeakAcrossSlots(){
        val first=VillagePlan.example()
        val h=EditHistory()
        h.record(first);assertEquals(first,h.undo(VillagePlan()))
        assertEquals(VillagePlan(),h.redo(first));h.clear()
        assertNull(h.undo(first))
        repeat(50){h.record(first)}
        assertEquals(32,(0..50).count{h.undo(first)!=null})
    }
    @Test fun refuseCollisionAndBadSave(){
        val v=VillagePlan.example()
        assertNull(v.withItem(Building(Supply.BOX,v.track.first())))
        assertNull(v.withItem(v.items.first()))
        assertNull(VillagePlan.read("v1|1|LAMP,NaN,0,0,1|"))
        assertNull(VillagePlan.read("v2|2||"))
        assertNull(VillagePlan.read("v1|1||0.0,0.0"))
        assertNull(VillagePlan.read("v1|4||"))
    }
    @Test fun randomPlacementNeverOverwritesOrEscapes(){
        val rnd=Random(631)
        repeat(20){
            var v=VillagePlan(track=if(it%2==0)loopTemplate()else emptyList())
            repeat(36){
                val k=Supply.entries.random(rnd)
                v.place(k,GroundPoint(rnd.nextFloat()*4-2,rnd.nextFloat()*3-1.5f))?.let{
                    assertEquals(v.items,it.items.dropLast(1))
                    assertTrue(it.valid());v=it
                }
            }
            assertTrue(v.items.size<=MAX_BUILDINGS)
            assertEquals(v,VillagePlan.read(v.encode()))
        }
    }
}
