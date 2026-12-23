package studio.northwindow.workshop.content

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*
import kotlin.random.Random
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

class EternalNightTest {
    private fun play(from:NightGame=NightGame(NightBook()).begin()):NightGame {
        var g=from
        for(i in g.book.progress until NIGHT_LENGTH){
            if(g.phase==NightPhase.LISTEN)g=g.answer()
            assertEquals(NightPhase.ANSWER,g.phase)
            assertEquals(nightTune[i]-'0',g.expected)
            g=g.strike(g.expected)
            assertEquals(i+1,g.book.progress)
        }
        assertEquals(NightPhase.CHOOSE,g.phase)
        return g
    }
    @Test fun listenRepeatAndFinishAllThreeWishes(){
        assertEquals(listOf(3,4,5),nightPhrases.map{it.length})
        assertEquals(NIGHT_LENGTH,nightTune.length)
        var g=play()
        assertSame(g,g.confirm())
        for(w in NightWish.entries){
            assertFalse(g.book.has(w))
            assertSame(g,g.replay(w))
            g=g.strike((w.ordinal+1)%3).strike(w.ordinal).confirm()
            assertTrue(g.finale)
            assertTrue(g.book.has(w))
            assertEquals(w,g.book.last)
            assertSame(g,g.strike(0))
            val old=g.book
            g=NightGame(NightBook.read(old.pack()))
            assertEquals(old,g.book)
            assertEquals(NightPhase.REST,g.phase)
            assertEquals(old,g.replay(w).book)
            g=g.begin()
        }
        assertEquals(7,g.book.wishes)
        assertEquals(7,play(g.begin(restart=true)).book.wishes)
    }
    @Test fun restartsAtEveryPossibleInterruptionKeepProgress(){
        for(i in 0..12){
            val base=NightBook(i,song="021---201",invited=true)
            val resumed=NightGame(NightBook.read(base.pack())).begin()
            assertEquals(i,resumed.book.progress)
            assertEquals(base.song,play(resumed).book.song)
            if(i<12){
                assertEquals(NightPhase.LISTEN,resumed.phase)
                assertSame(resumed,resumed.strike(1))
                val ready=resumed.answer()
                val missed=ready.strike((ready.expected+1)%3)
                assertTrue(missed.wrong)
                assertEquals(base,missed.book)
                assertEquals(ready,missed.listen().answer())
                assertEquals(ready.strike(ready.expected),missed.strike(ready.expected))
            }
        }
    }
    @Test fun slotsAndMalformedDataCannotBleedIntoEachOther(){
        val data=(0..2).associate{slot->
            NightBook.key(slot) to NightBook(slot,song="$slot--$slot",bpm=nightTempos[slot],invited=true).pack()
        }
        assertEquals(3,data.size)
        for(i in 0..2){
            val read=NightBook.read(data[NightBook.key(i)])
            assertEquals(i,read.progress)
            assertEquals("$i--$i",read.song)
            assertEquals(nightTempos[i],read.bpm)
        }
        for(bad in listOf(null,"","HOME","n2|12|7|HOME|000|120|1","n1|42|8|HOME|---|0|4","0".repeat(1000)))
            assertEquals(NightBook(),NightBook.read(bad))
        val partial=NightBook.read("n1|7|1|HOME|02x1|-42|1")
        assertEquals(NightBook(7,1,NightWish.PEACE,"",96,true),partial)
        assertFalse(NightBook.validSong("--------"))
        assertFalse(NightBook.validSong("1".repeat(13)))
    }
    @Test fun replayDoesNotReplaceTheCurrentChoiceOrSong(){
        val album=NightBook(12,7,NightWish.COURAGE,"0-1-2-2-1002",120,true)
        val g=NightGame(album)
        for(wish in NightWish.entries){
            assertEquals(wish,g.replay(wish).choice)
            assertEquals(g,g.replay(wish).stop())
        }
    }
    @Test fun allLyricsFitFourLetterRows(){
        for(text in NightWish.entries.map{it.reply}+MIDNIGHT_INVITATION){
            assertTrue(text.length in 18..72)
        }
    }
    @Test fun melodyIsStableAtDifferentFrameRates(){
        for(fps in listOf(24,30,60,72,90,120))for(bpm in nightTempos){
            val notes="0-1-2-2-1002"
            val player=ChimeSequence(notes,bpm)
            val decoded=StringBuilder()
            var frames=0
            while(!player.done && frames<fps*14){
                frames++
                if(player.tick(1f/fps) && !player.done)decoded.append(if(player.lane<0)'-' else '0'+player.lane)
            }
            assertEquals(notes,decoded.toString())
            assertEquals(.35f+notes.length*60f/bpm,frames.toFloat()/fps,1.2f/fps)
            assertFalse(player.tick(1f))
        }
    }
    @Test fun pausedAndLateFramesCannotPlayAnEntireChordAtOnce(){
        val tune=ChimeSequence(nightTune,120,0f)
        assertFalse(tune.tick(0f));assertFalse(tune.tick(Float.NaN))
        assertEquals(-1,tune.index)
        assertTrue(tune.tick(2.1f))
        assertEquals(4,tune.index)
        assertFalse(tune.tick(.01f))
        assertTrue(tune.tick(50f))
        assertTrue(tune.done)
        assertEquals(-1,tune.lane)
    }
    @Test fun fingerMustLeaveTheTriggerBetweenHitsAndTrackingLoss(){
        val contact=ChimeTouch()
        assertEquals(-1,contact.sample(.01f,0))
        assertEquals(-1,contact.sample(.25f,1))
        assertEquals(1,contact.sample(.07f,1))
        repeat(20){assertEquals(-1,contact.sample(.035f,1))}
        assertEquals(-1,contact.sample(.10f,1))
        assertEquals(-1,contact.sample(.025f,1))
        contact.sample(.3f,1);contact.clear()
        assertEquals(-1,contact.sample(.03f,1))
        contact.sample(.3f,2)
        assertEquals(2,contact.sample(.03f,2))
    }
    @Test fun clocksFollowMusicFallBackOnErrorAndReachFinalLetter(){
        val timeline=NightTimeline()
        repeat(20){assertEquals(0f,timeline.step(.05f,0,false),0f)}
        assertEquals(1f,timeline.step(.05f,1000,false),.001f)
        assertEquals(0f,timeline.step(.05f,900,false),0f)
        assertFalse(timeline.silent)
        repeat(85){timeline.step(.05f,1000,false)}
        assertTrue(timeline.silent)
        val t=timeline.time
        timeline.step(.05f,22000,false)
        assertEquals(t+.05f,timeline.time,.001f)
        repeat(1000){timeline.step(.05f,null,false)}
        assertTrue(timeline.done)
        assertEquals(NIGHT_SECONDS,timeline.time,0f)
        val muted=NightTimeline()
        repeat(2400){muted.step(1f/60f,null,false)}
        assertTrue(muted.done)
        val music=NightTimeline()
        music.step(.02f,35340,false)
        music.step(.02f,35340,true)
        assertTrue(music.done)
    }
    @Test fun lanternsAreContinuousAndKeepViewerClearance(){
        for(w in NightWish.entries)for(i in 0..11){
            var prev=lanternPose(i,0f,w)
            assertEquals(0f,prev.scale,0f)
            var visible=0
            for(frame in 1..2250){
                val p=lanternPose(i,frame/60f,w)
                assertTrue(p.scale in 0f..1f && p.z<-.78f && abs(p.x)<.7f)
                assertTrue(p.y in -.2f..1f && p.turn.isFinite())
                assertTrue(abs(p.x-prev.x)<.012f && abs(p.y-prev.y)<.012f && abs(p.z-prev.z)<.012f)
                if(p.scale>.01f)visible++
                prev=p
            }
            assertTrue(visible>1200)
            assertEquals(0f,prev.scale,0f)
        }
    }
    @Test fun clockTowerUsesExistingCollisionAndSaveRules(){
        val tower=Building(Supply.CLOCK,GroundPoint(0f,0f))
        val plan=VillagePlan(listOf(tower),loopTemplate())
        assertTrue(plan.valid())
        assertEquals(plan,VillagePlan.read(plan.encode()))
        assertNull(plan.withItem(tower))
        assertEquals(VillagePlan.example(),VillagePlan.read(VillagePlan.example().encode()))
        val rnd=Random(123)
        repeat(100){
            val moved=tower.copy(step=rnd.nextInt(6)).moved(GroundPoint(rnd.nextFloat()*4-2,rnd.nextFloat()*2-1))
            assertTrue(moved.valid)
        }
    }
    @Test fun originalBellSamplesAreDistinctAndUnclipped(){
        val tones=NightWish.entries.map{wish->
            val path="src/main/assets/sound/"+wish.mesh.replace("chime","midnight")+".wav"
            val raw=File(path).readBytes()
            val pcm=ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)
            assertEquals(44100,pcm.getInt(24))
            val count=(raw.size-44)/2
            var maxPeak=0
            var changes=0
            var prev=0
            for(i in 0 until count){
                val value=pcm.getShort(44+i*2).toInt()
                maxPeak=max(maxPeak,abs(value))
                if(i in 4410..22049 && prev<0 && value>=0)changes++
                prev=value
            }
            assertTrue(maxPeak in 10000..30000)
            assertTrue(abs(prev)<50)
            changes/.4f
        }
        for(i in tones.indices)assertEquals(listOf(587.33f,739.99f,880f)[i],tones[i],6f)
    }
}
