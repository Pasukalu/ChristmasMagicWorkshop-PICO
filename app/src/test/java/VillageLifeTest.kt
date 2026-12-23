package studio.northwindow.workshop.content

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class VillageLifeTest {
    @Test fun timeAndOverrides(){
        val auto=VillageSky.LOCAL
        assertEquals(VillageSky.DAWN,auto.resolve(6))
        assertEquals(VillageSky.FAIR,auto.resolve(12))
        assertEquals(VillageSky.FLURRY,auto.resolve(17))
        assertEquals(VillageSky.LIGHTS,auto.resolve(23))
        assertEquals(VillageSky.DAWN,VillageSky.DAWN.resolve(23))
    }
    @Test fun decorationsAndGifts(){
        val l=VillageLife()
        assertEquals(l,l.hang(0,4))
        val next=l.copy(visits=1,people=false,sky=VillageSky.FLURRY).hang(11,4).hang(0,0)
        assertEquals(next,VillageLife.read(next.pack()))
        assertEquals('4',next.charms.last())
        assertEquals('0',next.charms.first())
        assertEquals(l,l.hang(-1,3))
    }
    @Test fun corruptedState(){
        listOf(null,"v1|FAIR|0|000000000004|0","v1|FAIR|1|0|1","v1|FAIR|2|000000000000|1",
            "v1|UNKNOWN|1|000000000000|2","v1|FAIR|1|000000000000|-1").forEach{
            assertEquals(VillageLife(),VillageLife.read(it))
        }
    }
    @Test fun walkersAvoidRailsAndHouses(){
        for(plan in listOf(VillagePlan(),VillagePlan.example(),VillagePlan(track=loopTemplate(true)))){
            val paths=patrols(plan)
            assertEquals(3,paths.size)
            paths.forEach{path->
                repeat(101){
                    val p=path.start.mix(path.end,it/100f)
                    assertTrue(trackDistance(p,plan.track)>.14f)
                    assertTrue(plan.items.none{it.at.distance(p)<it.radius+.076f})
                }
            }
        }
    }
    @Test fun cabTurnsTowardNegativeZ(){
        val center=GroundPoint(.4f,.2f)
        val pose=CabPose(center,PI.toFloat()/2)
        val front=pose.local(GroundPoint(.8f,.2f))
        assertEquals(0f,front.x,.0001f)
        assertEquals(-.4f,front.z,.0001f)
        assertEquals(0f,pose.local(center).distance(GroundPoint(0f,0f)),.0001f)
    }
    @Test fun loopAndFigureEightStayBounded(){
        for(bends in listOf(false,true)){
            val route=loopTemplate(bends)
            val ride=CabRide(route)
            assertEquals(route.first(),ride.tick(.05f).pos)
            ride.running=true
            var celebrations=0
            repeat(8000){
                val lap=ride.laps
                val before=ride.pose
                if(it==800)ride.brisk=true
                val now=ride.tick(1f/60)
                if(ride.finishLap(lap,it/60f))celebrations++
                assertFalse(ride.finishLap(lap,it/60f))
                assertTrue(now.pos.distance(before.pos)<.003f)
                assertTrue(abs(now.heading-before.heading)<.0081f)
                assertTrue(trackDistance(now.pos,route)<.0001f)
            }
            assertEquals(1,celebrations)
            assertTrue(ride.laps>=1)
            ride.running=false
            val stopped=ride.pose
            assertEquals(stopped,ride.tick(60f))
            ride.running=true
            assertEquals(stopped,ride.tick(Float.NaN))
            assertTrue(ride.tick(50f).pos.distance(stopped.pos)<.001f)
        }
    }
}
