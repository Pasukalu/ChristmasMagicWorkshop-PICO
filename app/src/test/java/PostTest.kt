package studio.northwindow.workshop.content

import org.junit.Test
import org.junit.Assert.*
import kotlin.math.*
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

class PostTest {
    @Test fun orderedLightsAndFinale(){
        val m=MailRoute()
        assertFalse(m.ring(1,2));assertEquals(0,m.step)
        assertFalse(m.ring(0,2));assertFalse(m.ring(0,2))
        assertTrue(m.ring(1,2))
        m.reset();assertEquals(0,m.step)
        for(mask in 0..14)assertFalse(canWish(mask,true))
        assertFalse(canWish(15,false));assertTrue(canWish(15,true))
    }
    @Test fun handsMustTurnUpAndOpenDeliberately(){
        val gate=IntentGate()
        val a=Vertex(-.06f,0f,0f);val b=Vertex(.06f,0f,0f)
        assertNull(gate.cup(a,b,false,false,.02f))
        assertNull(gate.cup(a,b,true,true,.02f))
        repeat(15){assertNull(gate.cup(a,b,true,false,.02f))}
        repeat(12){gate.cup(a,b,true,false,.02f)}
        assertNotNull(gate.cup(a,b,true,false,.02f))
        val h=WishHold()
        repeat(40){assertFalse(h.sample(true,true,false,.02f))}
        assertFalse(h.sample(false,false,false,.02f))
        assertFalse(h.sample(false,true,true,.02f))
        repeat(40){h.sample(true,true,false,.02f)}
        repeat(4){assertFalse(h.sample(false,true,false,.02f))}
        assertTrue(h.sample(false,true,true,.02f))
        assertFalse(h.sample(false,true,true,.02f))
    }
    @Test fun globeMatchesDirection(){
        val (x,z)=miniaturePoint(-1f,2f,0f,-1f)
        assertTrue(x<0 && z>0);assertEquals(.238f,hypot(x,z),.0001f)
    }
    @Test fun tinyWindowRejected(){
        val v=listOf(Vertex(-.08f,.51f,-1.25f),Vertex(.08f,.51f,-1.25f),Vertex(.08f,.77f,-1.25f),Vertex(-.08f,.77f,-1.25f))
        assertNull(computeWallSpot(v,listOf(0,1,2,0,2,3),null,2.6f,true))
    }
    @Test fun deskMatrixAgainstShippedSnowMesh(){
        val model=File("src/main/assets/rail/drift.rail").let{if(it.exists())it else File("app",it.path)}
        val b=ByteBuffer.wrap(model.readBytes()).order(ByteOrder.LITTLE_ENDIAN)
        val n=b.getInt(4)
        val xs=List(n){b.getFloat(36+36*it)}
        val zs=List(n){b.getFloat(44+36*it)}
        val minX=xs.min();val maxX=xs.max();val minZ=zs.min();val maxZ=zs.max()
        var total=0;var placed=0
        for(screen in listOf(false,true))for(wi in (if(screen)120 else 60)..180 step 10)
        for(di in (if(screen)60 else 40)..100 step 10)for(shift in listOf(-.16f,0f,.16f))
        for(side in if(screen)listOf(-1,1)else listOf(1)){
            total++
            val lo=shift-wi/200f;val hi=shift+wi/200f;val back=-.45f-di/100f
            val a=Vertex(lo,0f,-.45f);val c=Vertex(hi,0f,back)
            val grid=SnowMap()
            grid.triangle(a,Vertex(hi,0f,-.45f),c,true)
            grid.triangle(a,c,Vertex(lo,0f,back),true)
            val l=if(side==1)hi-.65f else lo+.05f
            if(screen)grid.obstacle(l,back,l+.6f,back+.30f)
            val p=grid.chooseTable(0f)?:continue
            placed++
            val (sx,sz)=safeMat(p.compact)
            val x0=p.x+minX*sx*p.scale;val x1=p.x+maxX*sx*p.scale
            val z0=p.z+minZ*sz*p.scale;val z1=p.z+maxZ*sz*p.scale
            assertTrue("desk case $total",x0>=lo && x1<=hi && z0>=back && z1<=-.45f)
            if(screen)assertTrue("monitor $total",x1<=l || x0>=l+.6f || z0>=back+.3f)
        }
        println("Desk checks $placed / $total accepted")
        assertEquals(483,total);assertTrue(placed>390)
    }
}
