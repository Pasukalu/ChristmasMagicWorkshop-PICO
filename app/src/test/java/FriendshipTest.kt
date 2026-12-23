package studio.northwindow.workshop.content

import org.junit.Test
import org.junit.Assert.*

class FriendshipTest {
    @Test fun allBadgesAndCosmeticUnlocksSurviveReload(){
        var f=Friendship()
        assertEquals(f,f.wear(Costume.CROWN))
        assertEquals(f,f.open())
        Kindness.entries.forEach { k->
            f=f.earn(k)
            assertTrue(f.has(k))
            assertEquals(f,Friendship.read(f.encode()))
        }
        assertTrue(f.available)
        f=f.wear(Costume.CROWN).open()
        assertTrue(f.opened);assertFalse(f.available)
        assertEquals(Costume.CROWN,Friendship.read(f.encode()).look)
        repeat(24){f=f.earn(Kindness.PAT)}
        assertEquals(12,f.hearts)
    }
    @Test fun aParkedHandOnlyCountsOnce(){
        val tap=PetTouch()
        assertEquals(1,(0..400).count{tap.sample(true,.011f)})
        repeat(8){tap.sample(false,.02f)}
        assertFalse(tap.sample(true,.02f))
        repeat(20){tap.sample(false,.02f)}
        assertEquals(1,(0..22).count{tap.sample(true,.02f)})
        tap.reset()
        assertFalse(tap.sample(true,.05f))
    }
    @Test fun damagedWardrobeCannotUnlockAwards(){
        assertEquals(Friendship(),Friendship.read("123,15,2,1"))
        assertEquals(Friendship(),Friendship.read("0,0,3,1"))
        assertEquals(Friendship(),Friendship.read(null))
    }
}
