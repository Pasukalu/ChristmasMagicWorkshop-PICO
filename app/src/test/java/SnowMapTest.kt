package studio.northwindow.workshop.content
import org.junit.Test
import org.junit.Assert.*

class SnowMapTest {
    private fun room():SnowMap {
        val m=SnowMap()
        val a=Vertex(-4f,0f,0f);val b=Vertex(4f,0f,0f)
        val c=Vertex(4f,0f,-5f);val d=Vertex(-4f,0f,-5f)
        m.triangle(a,b,c,true);m.triangle(a,c,d,true)
        return m
    }
    @Test fun noFloorOrNoSpace(){
        assertNull(SnowMap().choose(0f))
        val m=room()
        m.obstacle(-4f,-5f,4f,0f)
        assertNull(m.choose(0f))
    }
    @Test fun bedAtCenter(){
        val m=room()
        assertEquals(1f,m.choose(0f)!!.scale,.001f)
        m.obstacle(-1f,-4.2f,1f,-2.4f)
        val p=m.choose(0f)!!
        assertTrue(p.z-1.16f*p.scale> -2.28f || kotlin.math.abs(p.x)-2.18f*p.scale>1.12f)
        assertTrue(p.scale<1f)
    }
    @Test fun lowCeilingAndSideTable(){
        val m=room()
        m.obstacle(.65f,-3.2f,1.35f,-1f)
        val p=m.choose(0f,.72f)!!
        assertTrue(p.x+2.18f*p.scale<.53f)
        assertTrue(p.scale<=.72f)
        val st=m.stats()
        assertTrue(st.floorCells>0 && st.blockedCells>0 && st.freeArea>5f)
    }
    @Test fun tabletopSnowVillage(){
        val m=SnowMap()
        // Realistic 1.6m x 0.9m desk in front of user (z in -1.35..-0.45)
        val a=Vertex(-.8f,0f,-.45f);val b=Vertex(.8f,0f,-.45f)
        val c=Vertex(.8f,0f,-1.35f);val d=Vertex(-.8f,0f,-1.35f)
        m.triangle(a,b,c,true);m.triangle(a,c,d,true)
        // Monitor placed on right-back of desk
        m.obstacle(.15f,-1.35f,.75f,-1.05f)
        val p=m.chooseTable(0f)!!
        assertTrue(p.scale in .12f..(.40f))
        assertTrue(p.z in -1.35f..-.45f)
    }
    @Test fun adaptiveGiftAntiClipping(){
        // Narrow bedroom corridor: only 1.9m wide (-0.95..0.95) so outer gifts/hearth would clip into walls!
        val m=SnowMap()
        val a=Vertex(-.95f,0f,0f);val b=Vertex(.95f,0f,0f)
        val c=Vertex(.95f,0f,-4f);val d=Vertex(-.95f,0f,-4f)
        m.triangle(a,b,c,true);m.triangle(a,c,d,true)
        // Obstacles right outside the narrow corridor walls
        m.obstacle(-2f,-4f,-.95f,0f)
        m.obstacle(.95f,-4f,2f,0f)
        val site=m.chooseCompact(0f)!!
        val fit=m.fitProps(site,compact=true)
        assertFalse(fit.hearth)
        // Every surviving gift MUST lie strictly inside the unblocked corridor (-0.95..0.95)
        val placed=fit.gifts.filterNotNull()
        assertTrue(placed.isNotEmpty())
        for((gx,_) in placed){
            val wx=site.x+gx*site.scale
            assertTrue("Gift clipped wall at x=$wx", wx in -.85f..(.85f))
        }
    }
    @Test fun angledWallNormalMount(){
        // A 45-degree oblique wall directly in front of user (cx=0, cz=-2.0), rotated 45 deg in XZ!
        // Radial yaw would falsely be 0 deg; true surface normal yaw MUST be ~45 deg!
        val v=listOf(
            Vertex(-.5f,1.2f,-2.5f),
            Vertex(.5f,1.2f,-1.5f),
            Vertex(.5f,2.0f,-1.5f),
            Vertex(-.5f,2.0f,-2.5f)
        )
        val ws=computeWallSpot(v,listOf(0,1,2,0,2,3),null,2.6f,false)!!
        // Normal of segment (-0.5,-2.5)->(0.5,-1.5) pointing toward (0,0) is (-0.707, +0.707) -> yaw = -45 deg
        assertEquals(-45f,ws.yaw,1.0f)
        assertTrue(ws.nz>0.7f && ws.nx<-0.7f)
    }
}

