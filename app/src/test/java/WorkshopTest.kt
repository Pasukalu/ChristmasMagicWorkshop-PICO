package studio.northwindow.workshop.content
import org.junit.Test
import org.junit.Assert.*
import studio.northwindow.workshop.content.Piece.*

class WorkshopTest {
    @Test fun fullRun() {
        val w=Workshop()
        listOf(listOf(HOUSE),listOf(HOUSE,TRAIN),listOf(LIGHT,LIGHT,LIGHT),listOf(HOUSE),listOf(HOUSE,TREE,GIFT),Piece.entries).forEachIndexed { n,row ->
            assertFalse(w.deliver())
            row.forEachIndexed { i,p -> w.place(i,p) }
            w.aurora=true;w.snow=true;w.awakened=true
            assertTrue(Workshop.read(w.pack()).ready())
            assertTrue(w.deliver())
            assertEquals(n+1,w.order)
        }
        assertFalse(w.deliver())
        assertNotNull(w.cells[0])
    }
    @Test fun editAndResume() {
        val w=Workshop()
        w.place(0,TRAIN);w.place(1,TRAIN)
        assertNull(w.cells[0])
        w.swap(1,5);w.adjust(5,true);w.adjust(5,false)
        assertEquals(Ornament(TRAIN,1,2),Workshop.read(w.pack()).cells[5])
        assertEquals(Workshop().pack(),Workshop.read("bad").pack())
    }
    @Test fun magicRequired() {
        val w=Workshop()
        w.place(0,HOUSE)
        assertFalse(w.ready())
        w.snow=true
        assertTrue(w.deliver())
        w.place(0,HOUSE);w.place(1,TRAIN)
        assertFalse(w.ready())
    }
}
