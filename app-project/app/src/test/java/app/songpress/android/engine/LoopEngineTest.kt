package app.songpress.android.engine

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.io.RandomAccessFile
import kotlin.math.*

class LoopEngineTest {
    private inline fun testDir(block:(File)->Unit){val d=Files.createTempDirectory("loop-test").toFile();try{block(d)}finally{d.deleteRecursively()}}
    private fun fixture(dir:File,rate:Int=48000,channels:Int=2,seconds:Double=4.0,signal:(Long,Int)->Double):File {
        val f=File(dir,"input.wav");val n=(rate*seconds).roundToLong()
        Mastering.PcmWriter(f,Mastering.Wav(rate,channels,n,44)).use{w->val a=DoubleArray(channels);for(i in 0 until n){for(c in a.indices)a[c]=signal(i,c);w.write(a)};w.checkComplete()};return f
    }
    private fun sample(f:File,frame:Long,ch:Int=0):Double {val w=Mastering.inspect(f);return RandomAccessFile(f,"r").use{r->r.seek(w.offset+(frame*w.channels+ch)*2);java.lang.Short.reverseBytes(r.readShort()).toInt()/32768.0}}
    @Test fun durationAndEngineHeadroom(){val s=LoopEngine.Spec(4,123,"A minor");assertEquals(960.0/123,s.seconds,1e-12);assertEquals((960.0/123*44100).roundToLong(),s.frames(44100));assertTrue(s.renderSeconds()>s.seconds+240.0/123);assertEquals(15,LoopEngine.Spec(1,180,"").renderSeconds())}
    @Test fun exactFrameLengthAndMetadata()=testDir{d->
        val src=fixture(d,44100,1,6.0){i,_->.3*sin(2*PI*317*i/44100)};val original=src.readBytes();val out=File(d,"loop.wav");val spec=LoopEngine.Spec(2,137,"Bb major",150)
        val r=LoopEngine.render(src,out,spec,0.1);assertEquals(spec.frames(44100),r.frames);assertEquals(r.frames,Mastering.inspect(out).frames);assertArrayEquals(original,src.readBytes());assertTrue(out.readBytes().toString(Charsets.ISO_8859_1).contains("BPM=137; key=Bb major; bars=2"));assertTrue(abs(r.startSec-.1)<=60.0/spec.bpm+1.0/44100)
    }
    @Test fun searchesBeyondTwelveMillisecondsWithoutChangingLength()=testDir{d->
        val rate=24000; val src=fixture(d,rate,1,5.0){i,_->
            val t=i.toDouble()/rate
            val x=.4*sin(2*PI*317*t)
            if(t>=2.0 && t<4.0 && t !in 2.8..3.2) -x else x
        }
        val spec=LoopEngine.Spec(1,120,"C major",100)
        val r=LoopEngine.render(src,File(d,"wide.wav"),spec,.4)
        assertTrue("expected a shift larger than 12 ms: ${r.startSec}", abs(r.startSec-.4)>.012)
        assertTrue(abs(r.startSec-.4)<=.5+1.0/rate)
        assertEquals(spec.frames(rate),r.frames)
    }
    @Test fun seamMatchesSourceContinuation()=testDir{d->
        val src=fixture(d){i,c->.4*sin(2*PI*(if(c==0)317.37 else 193.87)*i/48000)};val out=File(d,"loop.wav");val r=LoopEngine.render(src,out,LoopEngine.Spec(1,123,"D minor"),.2)
        val at=(r.startSec*r.rate).roundToLong();for(c in 0..1){val expected=sample(src,at+r.frames,c)-sample(src,at+r.frames-1,c);val actual=sample(out,0,c)-sample(out,r.frames-1,c);assertEquals(expected,actual,0.0001)}
    }
    @Test fun rejectsShortInputAndInvalidStart()=testDir{d->val src=fixture(d,seconds=2.0){i,_->.2*sin(i*.01)};val o=File(d,"o.wav");assertTrue(runCatching{LoopEngine.render(src,o,LoopEngine.Spec(1,120,""))}.isFailure);assertFalse(o.exists());assertTrue(runCatching{LoopEngine.render(src,o,LoopEngine.Spec(1,180,""),1.0)}.isFailure);assertFalse(o.exists())}
    @Test fun cancellationCleansTemporaryOutput()=testDir{d->val src=fixture(d){i,_->.2*sin(i*.01)};val out=File(d,"out.wav");assertTrue(runCatching{LoopEngine.render(src,out,LoopEngine.Spec(1,120,"")){error("cancel")}}.isFailure);assertFalse(out.exists());assertTrue(src.isFile)}
}
