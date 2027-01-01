package app.songpress.android.engine

import java.io.File
import java.io.RandomAccessFile
import kotlin.math.*

/** Sample-accurate 4/4 loop extraction; uses a nominal BPM, not beat detection. */
object LoopEngine {
    val barsOptions = listOf(1, 2, 4, 8, 16)
    data class Spec(val bars: Int, val bpm: Int, val key: String, val crossfadeMs: Int = 100) {
        init { require(bars in barsOptions && bpm in 40..240 && crossfadeMs in 50..200) }
        val seconds get() = bars * 240.0 / bpm
        fun frames(rate: Int) = (seconds * rate).roundToLong()
        fun renderSeconds() = ceil((bars + 2) * 240.0 / bpm).toInt().coerceAtLeast(15)
    }
    data class Result(val frames: Long, val rate: Int, val startSec: Double, val crossfadeMs: Int, val correlation: Double)
    fun sourceSeconds(file: File): Double = Mastering.inspect(file).let { it.frames.toDouble()/it.rate }
    fun maximumStart(file: File, spec: Spec): Double = Mastering.inspect(file).let {
        (it.frames-spec.frames(it.rate)-fadeFrames(it.rate,spec)).toDouble()/it.rate
    }
    private fun fadeFrames(rate: Int, spec: Spec) = (rate * spec.crossfadeMs / 1000.0).roundToInt().coerceAtLeast(2)
    private fun read(f: RandomAccessFile, w: Mastering.Wav, start: Long, count: Int): ShortArray {
        f.seek(w.offset+start*w.channels*2)
        val bytes=ByteArray(count*w.channels*2); f.readFully(bytes)
        return ShortArray(count*w.channels) { i -> ((bytes[i*2].toInt() and 255) or (bytes[i*2+1].toInt() shl 8)).toShort() }
    }
    /** Match the first crossfade window to the audio immediately following the loop.
     * At output frame 0, the following sample is used exactly; the wrap is continuous.
     * Moving the complete window keeps the requested number of frames unchanged.
     */
    fun render(input: File, output: File, spec: Spec, requestedStart: Double = 0.0, progress: (Double)->Unit = {}): Result {
        require(input.canonicalFile != output.canonicalFile && !output.exists() && requestedStart.isFinite() && requestedStart >= 0)
        val w=Mastering.inspect(input); val n=spec.frames(w.rate); val fade=fadeFrames(w.rate,spec)
        val maxStart=w.frames-n-fade
        require(maxStart>=0) { "Insufficient audio for loop and crossfade" }
        require(requestedStart*w.rate<=maxStart+0.5) { "Start past usable audio" }
        require((output.parentFile?.usableSpace ?: 0L) > n*w.channels*2+1024*1024) { "Insufficient storage" }
        var success=false
        try {
            RandomAccessFile(input,"r").use { f ->
                val requested=(requestedStart*w.rate).roundToLong().coerceIn(0,maxStart)
                val radius=(w.rate*60.0/spec.bpm).roundToInt(); val low=max(0L,requested-radius); val high=min(maxStart,requested+radius)
                val searchSize=(high-low).toInt()+fade
                val head=read(f,w,low,searchSize); val continuation=read(f,w,low+n,searchSize)
                val stride=max(1,w.rate/4000); val step=max(1,w.rate/200)
                var best=Double.NEGATIVE_INFINITY; var bestCorr=0.0; var chosen=requested
                fun score(at: Long) {
                    val offset=(at-low).toInt(); var cross=0.0; var aa=0.0; var bb=0.0
                    for (i in 0 until fade step stride) for(c in 0 until w.channels) {
                        val a=head[(offset+i)*w.channels+c].toDouble(); val b=continuation[(offset+i)*w.channels+c].toDouble()
                        cross+=a*b;aa+=a*a;bb+=b*b
                    }
                    val corr=if(aa>0 && bb>0) (cross/sqrt(aa*bb)).coerceIn(-1.0,1.0) else 0.0
                    val weighted=corr-.035*abs(at-requested)/max(1,radius)
                    if(weighted>best) { best=weighted;bestCorr=corr;chosen=at }
                }
                score(requested); var candidate=low
                while(candidate<=high){score(candidate);candidate+=step};score(high)
                val coarseBest=chosen; val fineStep=max(1,w.rate/2000)
                candidate=max(low,coarseBest-step.toLong())
                val refineEnd=min(high,coarseBest+step.toLong())
                while(candidate<=refineEnd){score(candidate);candidate+=fineStep};score(refineEnd)
                val a=read(f,w,chosen,fade); val b=read(f,w,chosen+n,fade)
                val blend=DoubleArray(fade*w.channels); var peak=0.0
                for(i in 0 until fade) {
                    val t=i.toDouble()/(fade-1); val gainA=sin(t*PI/2);val gainB=cos(t*PI/2)
                    // Correlated material needs less gain than unrelated material to avoid a level bump.
                    val norm=sqrt(1+2*max(0.0,bestCorr)*gainA*gainB)
                    for(c in 0 until w.channels){val k=i*w.channels+c;val x=(a[k]*gainA+b[k]*gainB)/32768.0/norm;blend[k]=x;peak=max(peak,abs(x))}
                }
                // Measure the rest too: a constant gain preserves the seam, avoids clipping and gives -1 dBFS headroom.
                var scan=fade.toLong()
                while(scan<n){val count=min(4096L,n-scan).toInt(); val raw=read(f,w,chosen+scan,count)
                    for(x in raw)peak=max(peak,abs(x.toInt())/32768.0);scan+=count;progress(.25*scan/n)}
                val ceiling=10.0.pow(-1.0/20.0)
                val scale=if(peak>ceiling) ceiling/peak else 1.0
                Mastering.PcmWriter(output,Mastering.Wav(w.rate,w.channels,n,44)).use { writer ->
                    val frame=DoubleArray(w.channels); var i=0L
                    while(i<n){
                        val count=min(4096L,n-i).toInt();val raw=read(f,w,chosen+i,count)
                        for(j in 0 until count){
                            for(c in frame.indices){val k=(i+j)*w.channels+c; frame[c]=(if(i+j<fade)blend[k.toInt()] else raw[j*w.channels+c]/32768.0)*scale}
                            writer.write(frame)
                        }
                        i+=count;progress(.25+.75*i/n)
                    }
                    writer.checkComplete()
                }
                addComment(output,spec)
                check(Mastering.inspect(output).frames==n)
                success=true
                return Result(n,w.rate,chosen.toDouble()/w.rate,spec.crossfadeMs,bestCorr)
            }
        } finally { if(!success)output.delete() }
    }
    /** Standard RIFF LIST/INFO comment; the WAV remains directly playable. */
    private fun addComment(file: File,spec: Spec) {
        val comment=("SongLynx loop; BPM=${spec.bpm}; key=${spec.key.replace(Regex("[^A-Za-z0-9 #_-]"),"")}; bars=${spec.bars}; meter=4/4; crossfade_ms=${spec.crossfadeMs}\u0000").toByteArray(Charsets.US_ASCII)
        RandomAccessFile(file,"rw").use { f ->
            fun int(v:Int)=f.writeInt(Integer.reverseBytes(v))
            val padding=comment.size and 1
            f.seek(f.length()); f.writeBytes("LIST");int(4+8+comment.size+padding);f.writeBytes("INFO");f.writeBytes("ICMT");int(comment.size);f.write(comment);if(padding!=0)f.write(0)
            f.seek(4);int((f.length()-8).toInt())
        }
    }
}
