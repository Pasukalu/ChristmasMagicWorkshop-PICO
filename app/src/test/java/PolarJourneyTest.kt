package studio.northwindow.workshop.content

import kotlin.math.*
import org.junit.Test
import org.junit.Assert.*

class PolarJourneyTest {
    @Test fun fullRouteWithColdRestartsAndTapFallback(){
        var q=PolarJourney("outdated")
        assertEquals(PolarStep.INVITE,q.step)
        assertFalse(q.touch(PolarStep.JOIN,0f))
        for(step in PolarStep.entries.dropLast(1)){
            val t=step.ordinal*2f
            assertEquals(step,q.step)
            if(step==PolarStep.ICE){
                assertFalse(q.touch(step,t))
                assertFalse(q.touch(step,t+.1f))
                assertFalse(q.touch(step,t+.4f))
                assertTrue(q.touch(step,t+.8f))
            }else if(step==PolarStep.TRAIN){
                assertFalse(q.touch(step,t))
                assertTrue(q.armed)
                assertTrue(q.frame(t,.016f,false,false,false,false,true))
            }else assertTrue(q.touch(step,t))
            assertFalse(q.touch(q.step,t+.05f))
            q=PolarJourney(q.step.name)
        }
        assertEquals(5,q.step.count)
        assertEquals(PolarStep.HOME,q.step)
        assertFalse(q.touch(q.step,55f))
    }
    @Test fun birdAndIceNeedActualPalms(){
        val q=PolarJourney("ROBIN")
        fun tick(i:Int,p:Boolean=false,c:Boolean=false,b:Boolean=false)=
            q.frame(i*.016f,.016f,p,c,b,false,false)
        repeat(45){assertFalse(tick(it,true))}
        q.cancelMotion()
        repeat(90){tick(100+it,true)}
        assertEquals(PolarStep.ICE,q.step)
        repeat(110){assertFalse(tick(200+it,c=true))}
        repeat(110){tick(320+it,c=true,b=true)}
        assertEquals(PolarStep.TRAIN,q.step)
        repeat(800){assertFalse(tick(450+it))}
        assertTrue(trainAtGate(359f));assertTrue(trainAtGate(-719f))
        assertFalse(trainAtGate(45f));assertFalse(trainAtGate(Float.NaN))
    }
    @Test fun handsCannotFinishOnLossOfTracking(){
        val q=PolarJourney("JOIN")
        repeat(60){q.frame(2f,.015f,false,true,true,false,false)}
        q.cancelMotion()
        assertFalse(q.frame(3f,.01f,false,false,true,true,false))
        repeat(60){q.frame(4f,.015f,false,true,true,false,false)}
        assertTrue(q.frame(5f,.01f,false,false,true,true,false))
        assertEquals(PolarStep.HOME,q.step)
    }
}
