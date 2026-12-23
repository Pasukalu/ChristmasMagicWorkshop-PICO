package studio.northwindow.workshop.content

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class SkyRailTest {
    @Test fun noCameraCrossingOrBunching(){
        for(scale in listOf(.12f,.255f,.5f,1f)){
            val z=min(-1.05f,-scale*2.8f)
            val r=SkyRail(Vertex(-.12f,.22f*scale,z+.46f*scale),Vertex(0f,2.23f*scale,z),scale)
            assertNull(r.pose(0f,0))
            assertNull(r.pose(1.01f,3))
            for(i in 0..300){
                val poses=(0..3).mapNotNull{ r.pose(i/300f,it) }
                for(c in poses)assertTrue(c.p.z<=-.67f && c.yaw.isFinite() && c.roll.isFinite())
                for(j in 1 until poses.size){
                    val a=poses[j-1].p;val b=poses[j].p
                    val d=hypot(hypot(a.x-b.x,a.z-b.z),a.y-b.y)
                    assertTrue("$scale $i $d",d>=r.scale*.35f)
                }
            }
        }
    }
}
