package studio.northwindow.workshop.content

import org.junit.Assert.*
import org.junit.Test

class KeepsakeTest {
    @Test fun verticalDragKeepsAngleAndClampsToBranches(){
        val b=Branch(3,.78f)
        assertEquals(Branch(7,.78f),b.drop(0f,8f,0f))
        assertEquals(Branch(0,.78f),b.drop(0f,-8f,0f))
        assertEquals(b,b.drop(.001f,.02f,0f))
    }

    @Test fun dragAroundTreeAndBack(){
        val b=Branch(2,0f)
        val back=b.drop(.1f,0f,-1f)
        assertTrue(back.z<0f)
        assertTrue(back.drop(0f,0f,1f).z>0f)
        assertTrue(b.drop(2f,0f,0f).x<=b.radius)
    }

    @Test fun preservesDotsAndDisconnectedStrokes(){
        val ink=listOf(listOf(PenPoint(.5f,.25f)),listOf(PenPoint(0f,1f),PenPoint(1f,0f)))
        assertEquals(ink,decodeInk(encodeInk(ink)))
        assertTrue(decodeInk("").isEmpty())
    }
}
