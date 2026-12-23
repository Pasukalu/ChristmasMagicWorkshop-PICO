package studio.northwindow.workshop.content
import org.junit.Assert.*
import org.junit.Test

class GestureTest {
    @Test fun spreadAndClose(){
        val g=Spread()
        for(open in listOf(false,true)){
            val start=if(open).55f else .22f
            repeat(6){ g.sample(start,.9f,open,.02f) }
            assertTrue(g.engaged)
            val end=if(open).25f else .50f
            g.sample(end,.8f,open,.02f)
            assertEquals(!open,g.sample(end,.1f,open,.02f))
            assertFalse(g.engaged)
        }
    }
    @Test fun jitterAndLostHands(){
        val g=Spread()
        repeat(6){g.sample(.3f,.9f,false,.02f)}
        g.sample(.38f,.8f,false,.02f)
        assertEquals(false,g.sample(.38f,.1f,false,.02f))
        repeat(6){g.sample(.3f,.9f,false,.02f)}
        repeat(10){assertNull(g.sample(null,0f,false,.02f))}
        assertFalse(g.engaged)
        assertNull(g.sample(.6f,.1f,false,.02f))
    }
    @Test fun inkRoundTrip(){
        val ink=listOf(listOf(PenPoint(.5f,.25f)),listOf(PenPoint(.1f,.9f),PenPoint(1f,0f)))
        assertEquals(ink,decodeInk(encodeInk(ink)))
        assertEquals(emptyList<Ink>(),decodeInk("bogus;"))
    }
    @Test fun palmUpNormalCheck(){
        val wrist=Vertex(0f,0f,0f)
        val mid=Vertex(0f,0f,-.16f)
        // Left hand palm up: index on -X, little on +X
        assertTrue(palmUp(wrist,Vertex(-.04f,0f,-.15f),mid,Vertex(.04f,0f,-.13f),true))
        // Left hand palm down: flipped X -> rejected
        assertFalse(palmUp(wrist,Vertex(.04f,0f,-.15f),mid,Vertex(-.04f,0f,-.13f),true))
        // Right hand palm up: index on +X, little on -X
        assertTrue(palmUp(wrist,Vertex(.04f,0f,-.15f),mid,Vertex(-.04f,0f,-.13f),false))
        // Right hand palm down -> rejected
        assertFalse(palmUp(wrist,Vertex(-.04f,0f,-.15f),mid,Vertex(.04f,0f,-.13f),false))
        // Clenched hand (short reach) -> rejected
        assertFalse(palmUp(wrist,Vertex(.04f,0f,-.05f),Vertex(0f,0f,-.07f),Vertex(-.04f,0f,-.05f),false))
    }
    @Test fun waveSnowGust(){
        val w=WaveTracker()
        // Slow hand movement never triggers snow gust
        for(i in 0..10){
            assertNull(w.sample(Vertex(i*.01f,0f,-1f),true,.02f))
        }
        // Deliberate open-hand wave triggers a gust once, then respects cooldown
        var fired:SnowGust?=null
        for(i in 1..9){
            val g=w.sample(Vertex(.10f+i*.032f,0f,-1f),true,.02f)
            if(g!=null)fired=g
        }
        assertNotNull(fired)
        assertTrue(fired!!.velocity.x>1f)
        // Immediate continuation during cooldown does not re-trigger
        assertNull(w.sample(Vertex(.45f,0f,-1f),true,.02f))
        // Tracking teleport spike ignored
        val w2=WaveTracker()
        assertNull(w2.sample(Vertex(0f,0f,-1f),true,.02f))
        assertNull(w2.sample(Vertex(2f,0f,-1f),true,.02f))
    }
    @Test fun cuppedWishAndClap(){
        // Cupped palms ~12 cm apart returns midpoint
        val mid=cuppedPalms(Vertex(-.06f,0f,-.6f),Vertex(.06f,0f,-.6f))
        assertNotNull(mid)
        assertEquals(0f,mid!!.x,.001f)
        // Too far apart -> null
        assertNull(cuppedPalms(Vertex(-.25f,0f,-.6f),Vertex(.25f,0f,-.6f)))
        // Clap detection: wide -> rapid close triggers once, then respects cooldown
        val c=ClapTracker()
        assertFalse(c.sample(Vertex(-.18f,0f,-.6f),Vertex(.18f,0f,-.6f),true,.02f))
        assertFalse(c.sample(Vertex(-.10f,0f,-.6f),Vertex(.10f,0f,-.6f),true,.02f))
        assertTrue(c.sample(Vertex(-.04f,0f,-.6f),Vertex(.04f,0f,-.6f),true,.02f))
        assertFalse(c.sample(Vertex(-.03f,0f,-.6f),Vertex(.03f,0f,-.6f),true,.02f))
    }
}
