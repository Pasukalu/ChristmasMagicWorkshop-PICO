package studio.northwindow.workshop.content

import java.io.File
import org.junit.Test
import org.junit.Assert.*

class ConcertTest {
    @Test fun compensateReleaseWithoutMovingTheMusicOrExtendingTheWindow(){
        for(offset in -160..160 step 20){
            val game=CatchRun(listOf(Note(2000,0),Note(2800,1)))
            val touch=2000+offset
            game.advance(judgedMs(touch,offset))
            assertTrue(game.strike(judgedMs(touch,offset),0))
            assertEquals(Timing.PERFECT,game.timing)
            assertFalse(game.strike(judgedMs(3001+offset,offset),1))
            assertEquals(Timing.MISSED,game.timing)
        }
        assertEquals(0,judgedMs(10,160))
        assertEquals(840,judgedMs(1000,Int.MAX_VALUE))
        assertEquals(1160,judgedMs(1000,Int.MIN_VALUE))
    }
    @Test fun allTracksCanBePlayedToCompletion(){
        for(cue in Cue.album){
            val chart=File("src/main/assets/concert/${cue.name.lowercase()}.mix").inputStream().use{ScoreMap.decode(it)}
            assertTrue(kotlin.math.abs(cue.seconds*1000-chart.duration)<=1000)
            val game=CatchRun(chart.notes)
            for(note in chart.notes)assertTrue(game.strike(note.at,note.lane))
            assertEquals(chart.notes.size,game.hits)
            assertEquals(game.hits,game.perfect)
            assertEquals(game.hits,game.longest)
            assertEquals(3,game.stars)
            assertEquals(setOf(0,1),chart.notes.map{it.lane}.toSet())
            assertTrue(chart.notes.last().at+200<chart.duration)
            for(note in chart.notes){
                fun rise(i:Int)=chart.level(note.at,i)-chart.level(note.at-40,i)
                assertTrue(rise(note.lane)+.032f>=rise(1-note.lane))
            }
        }
    }
    @Test fun missedNotesBreakComboAndWrongLaneDoesNotConsume(){
        val game=CatchRun(listOf(Note(500,0),Note(1000,1),Note(1600,0)))
        assertFalse(game.strike(500,1))
        assertTrue(game.strike(500,0))
        assertFalse(game.strike(501,0))
        game.advance(1201)
        assertEquals(0,game.chain)
        assertTrue(game.strike(1800,0))
        assertEquals(168,game.score)
    }
    @Test fun starThresholdsDoNotRoundUp(){
        assertEquals(0,concertStars(0,0))
        assertEquals(listOf(0,1,1,2,2,3,3),listOf(49,50,74,75,94,95,100).map{concertStars(it,100)})
        assertEquals(2,concertStars(42,45))
        assertEquals(3,concertStars(43,45))
    }
    @Test fun recordsAreIndependentPerSlotAndKeepBothBests(){
        val keys=(0..2).flatMap{slot->Cue.album.map{ConcertRecord.key(slot,it)}}
        assertEquals(15,keys.toSet().size)
        assertEquals("concert.1.STAR",ConcertRecord.key(1,Cue.STAR))
        val run=CatchRun(listOf(Note(500,0),Note(1250,1)))
        run.strike(500,0)
        assertEquals(ConcertRecord(104,3),ConcertRecord(60,3).improve(run))
        run.strike(1250,1)
        assertEquals(ConcertRecord(300,3),ConcertRecord(300,2).improve(run))
    }
    @Test fun feedbackAndScoringShareTheSameWindows(){
        for((offset,expected) in listOf(-201 to Timing.WAIT,-200 to Timing.EARLY,
                -96 to Timing.PERFECT,96 to Timing.PERFECT,200 to Timing.LATE,201 to Timing.MISSED)){
            val run=CatchRun(listOf(Note(1000,1)))
            assertEquals(offset in -200..200,run.strike(1000+offset,1))
            assertEquals(expected,run.timing)
            assertEquals(1,run.feedbackLane)
        }
    }
    @Test fun mixingSeparatesBusesAndClampsBothChannels(){
        val input=shortArrayOf(12,34,1000,0,0,1000,32767,32767,-32768,-32768)
        val out=ShortArray(8)
        mixBuses(input,1,out,4,1f,1f)
        assertArrayEquals(shortArrayOf(1000,810,810,1000,32767,32767,-32768,-32768),out)
        mixBuses(input,1,out,2,0f,1f)
        assertArrayEquals(shortArrayOf(0,0,810,1000),out.copyOf(4))
    }
    @Test fun shortOrExtendedAssetsCannotStart(){
        val input=File("src/main/assets/concert/star.mix").readBytes()
        assertThrows(java.io.EOFException::class.java){ScoreMap.decode(input.inputStream(0,input.size-1))}
        assertThrows(IllegalArgumentException::class.java){ScoreMap.decode((input+0.toByte()).inputStream())}
    }
    @Test fun blockedAndPartialWritesPreserveEveryStereoFrame(){
        for(cue in Cue.album){
            val chart=File("src/main/assets/concert/${cue.name.lowercase()}.mix").inputStream().use{ScoreMap.decode(it)}
            fun render(partial:Boolean):ShortArray {
                val result=ShortArray(chart.frames*2)
                val mixer=ConcertBuffer(chart)
                var pos=0
                var step=0
                while(!mixer.drained){
                    // Change mix and pause delivery halfway through a block.
                    val gain=if(pos>=result.size/2).32f else 1f
                    mixer.send(gain,1f){samples,offset,length->
                        val n=if(!partial)length else if(step++%4==0)0 else minOf(314,length)
                        samples.copyInto(result,pos,offset,offset+n)
                        pos+=n
                        n
                    }
                }
                assertEquals(chart.frames*2,pos)
                return result
            }
            assertArrayEquals(render(false),render(true))
        }
    }
}
