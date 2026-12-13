package com.keyzxthock.app.audio;

import android.content.Context;
import android.media.*;
import android.os.Build;
import android.view.KeyEvent;
import org.json.*;
import java.io.*;
import java.nio.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

public final class SoundpackRuntime {
 private static volatile SoundpackRuntime INSTANCE;
 private final Map<Integer,List<Segment>> mappings=new HashMap<>();
 private short[] pcm; private int sampleRate,channels; private AudioTrack track; private Thread mixer; private final AtomicBoolean running=new AtomicBoolean(false);
 private final BlockingQueue<Integer> pending=new LinkedBlockingQueue<>();
 private final List<Voice> voices=new ArrayList<>();
 private static class Segment{final int start,end;Segment(int s,int e){start=s;end=e;}}
 private static class Voice{int cursor,end;Voice(int s,int e){cursor=s;end=e;}}
 private SoundpackRuntime(){}
 public static synchronized void load(Context context,String directory)throws Exception{
  stop(); File dir=new File(new File(context.getFilesDir(),"soundpacks"),directory);
  File config=new File(dir,"config.json"),audio=new File(dir,"audio.ogg");
  if(!config.isFile()||!audio.isFile())throw new IOException("Saved soundpack files are missing");
  JSONObject root=new JSONObject(read(config));String audioName=root.optString("audio_file","audio.ogg");
  if(!"audio.ogg".equals(audioName)) {File declared=new File(dir,audioName);if(declared.getParentFile().equals(dir)&&declared.isFile())audio=declared;}
  JSONObject defs=root.getJSONObject("definitions");SoundpackRuntime r=new SoundpackRuntime();
  Iterator<String> keys=defs.keys();while(keys.hasNext()){String name=keys.next();int code=keyCode(name);if(code==0)continue;JSONObject def=defs.optJSONObject(name);JSONArray timing=def==null?null:def.optJSONArray("timing");if(timing==null)continue;List<Segment> list=new ArrayList<>();for(int i=0;i<timing.length();i++){JSONArray pair=timing.optJSONArray(i);if(pair==null||pair.length()<2)continue;double a=pair.optDouble(0,-1),b=pair.optDouble(1,-1);if(a>=0&&b>a)list.add(new Segment((int)Math.round(a),(int)Math.round(b)));}if(!list.isEmpty())r.mappings.put(code,list);}
  if(r.mappings.isEmpty())throw new IOException("No supported key mappings found in config.json");
  r.decode(audio);r.start();INSTANCE=r;
 }
 public static void playKey(int code){SoundpackRuntime r=INSTANCE;if(r!=null&&r.running.get()&&r.mappings.containsKey(code))r.pending.offer(code);}
 public static synchronized void stop(){SoundpackRuntime r=INSTANCE;if(r!=null){r.shutdown();INSTANCE=null;}}
 private static String read(File f)throws Exception{ByteArrayOutputStream o=new ByteArrayOutputStream();try(InputStream in=new FileInputStream(f)){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)o.write(b,0,n);}return o.toString("UTF-8");}
 private void decode(File file)throws Exception{
  MediaExtractor ex=new MediaExtractor();MediaCodec codec=null;ByteArrayOutputStream pcmOut=new ByteArrayOutputStream();
  try{
   ex.setDataSource(file.getAbsolutePath());int trackIndex=-1;MediaFormat fmt=null;
   for(int i=0;i<ex.getTrackCount();i++){MediaFormat f=ex.getTrackFormat(i);String mime=f.getString(MediaFormat.KEY_MIME);if(mime!=null&&mime.startsWith("audio/")){trackIndex=i;fmt=f;break;}}
   if(trackIndex<0)throw new IOException("No audio track in OGG file");ex.selectTrack(trackIndex);
   sampleRate=fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE);channels=fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
   String mime=fmt.getString(MediaFormat.KEY_MIME);codec=MediaCodec.createDecoderByType(mime);codec.configure(fmt,null,null,0);codec.start();
   MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();boolean inputDone=false,outputDone=false;
   while(!outputDone){
    if(!inputDone){int in=codec.dequeueInputBuffer(10000);if(in>=0){ByteBuffer ib=codec.getInputBuffer(in);if(ib==null)continue;ib.clear();int n=ex.readSampleData(ib,0);if(n<0){codec.queueInputBuffer(in,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM);inputDone=true;}else{long pts=ex.getSampleTime();codec.queueInputBuffer(in,0,n,pts,0);ex.advance();}}}
    int out=codec.dequeueOutputBuffer(info,10000);
    if(out>=0){ByteBuffer ob=codec.getOutputBuffer(out);if(ob!=null&&info.size>0){ob.position(info.offset);ob.limit(info.offset+info.size);byte[] chunk=new byte[info.size];ob.get(chunk);pcmOut.write(chunk);}if((info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0)outputDone=true;codec.releaseOutputBuffer(out,false);}
    else if(out==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){MediaFormat of=codec.getOutputFormat();sampleRate=of.getInteger(MediaFormat.KEY_SAMPLE_RATE);channels=of.getInteger(MediaFormat.KEY_CHANNEL_COUNT);int enc=of.containsKey(MediaFormat.KEY_PCM_ENCODING)?of.getInteger(MediaFormat.KEY_PCM_ENCODING):AudioFormat.ENCODING_PCM_16BIT;if(enc!=AudioFormat.ENCODING_PCM_16BIT)throw new IOException("Unsupported decoded PCM format: "+enc);}
   }
  }finally{if(codec!=null){try{codec.stop();}catch(Exception ignored){}codec.release();}ex.release();}
  byte[] bytes=pcmOut.toByteArray();if(bytes.length<2)throw new IOException("OGG decoder returned no PCM audio");int samples=bytes.length/2;pcm=new short[samples];ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(pcm);
 }
 private void start()throws Exception{
  int mask=channels==1?AudioFormat.CHANNEL_OUT_MONO:AudioFormat.CHANNEL_OUT_STEREO;
  int min=AudioTrack.getMinBufferSize(sampleRate,mask,AudioFormat.ENCODING_PCM_16BIT);if(min<=0)throw new IOException("Audio output is unsupported");
  int buffer=Math.max(min, sampleRate*channels*2/5);
  track=new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).setAudioFormat(new AudioFormat.Builder().setSampleRate(sampleRate).setChannelMask(mask).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build()).setBufferSizeInBytes(buffer).setTransferMode(AudioTrack.MODE_STREAM).build();
  if(track.getState()!=AudioTrack.STATE_INITIALIZED)throw new IOException("Could not initialize audio output");running.set(true);track.play();mixer=new Thread(this::mixLoop,"KeyzxThock-Audio");mixer.setPriority(Thread.MAX_PRIORITY);mixer.start();
 }
 private void mixLoop(){int frames=256,total=frames*channels;short[] out=new short[total];float[] mix=new float[total];while(running.get()){try{Integer code;while((code=pending.poll())!=null){List<Segment> opts=mappings.get(code);if(opts!=null&&!opts.isEmpty()){Segment s=opts.get(ThreadLocalRandom.current().nextInt(opts.size()));int a=Math.min(pcm.length,(int)((long)s.start*sampleRate/1000)*channels);int b=Math.min(pcm.length,(int)((long)s.end*sampleRate/1000)*channels);if(b>a)voices.add(new Voice(a,b));}}Arrays.fill(mix,0);for(Iterator<Voice> it=voices.iterator();it.hasNext();){Voice v=it.next();int n=Math.min(total,v.end-v.cursor);for(int i=0;i<n;i++)mix[i]+=pcm[v.cursor+i];v.cursor+=n;if(v.cursor>=v.end)it.remove();}for(int i=0;i<total;i++)out[i]=(short)Math.max(Short.MIN_VALUE,Math.min(Short.MAX_VALUE,mix[i]));int written=track.write(out,0,total,AudioTrack.WRITE_BLOCKING);if(written<0)Thread.sleep(5);}catch(InterruptedException e){Thread.currentThread().interrupt();break;}catch(Exception ignored){}}}
 private void shutdown(){running.set(false);if(mixer!=null)mixer.interrupt();if(track!=null){try{track.pause();track.flush();track.release();}catch(Exception ignored){}}pending.clear();voices.clear();}
 private static int keyCode(String s){switch(s){
 case "KeyA":return KeyEvent.KEYCODE_A;case "KeyB":return KeyEvent.KEYCODE_B;case "KeyC":return KeyEvent.KEYCODE_C;case "KeyD":return KeyEvent.KEYCODE_D;case "KeyE":return KeyEvent.KEYCODE_E;case "KeyF":return KeyEvent.KEYCODE_F;case "KeyG":return KeyEvent.KEYCODE_G;case "KeyH":return KeyEvent.KEYCODE_H;case "KeyI":return KeyEvent.KEYCODE_I;case "KeyJ":return KeyEvent.KEYCODE_J;case "KeyK":return KeyEvent.KEYCODE_K;case "KeyL":return KeyEvent.KEYCODE_L;case "KeyM":return KeyEvent.KEYCODE_M;case "KeyN":return KeyEvent.KEYCODE_N;case "KeyO":return KeyEvent.KEYCODE_O;case "KeyP":return KeyEvent.KEYCODE_P;case "KeyQ":return KeyEvent.KEYCODE_Q;case "KeyR":return KeyEvent.KEYCODE_R;case "KeyS":return KeyEvent.KEYCODE_S;case "KeyT":return KeyEvent.KEYCODE_T;case "KeyU":return KeyEvent.KEYCODE_U;case "KeyV":return KeyEvent.KEYCODE_V;case "KeyW":return KeyEvent.KEYCODE_W;case "KeyX":return KeyEvent.KEYCODE_X;case "KeyY":return KeyEvent.KEYCODE_Y;case "KeyZ":return KeyEvent.KEYCODE_Z;
 case "Digit0":return KeyEvent.KEYCODE_0;case "Digit1":return KeyEvent.KEYCODE_1;case "Digit2":return KeyEvent.KEYCODE_2;case "Digit3":return KeyEvent.KEYCODE_3;case "Digit4":return KeyEvent.KEYCODE_4;case "Digit5":return KeyEvent.KEYCODE_5;case "Digit6":return KeyEvent.KEYCODE_6;case "Digit7":return KeyEvent.KEYCODE_7;case "Digit8":return KeyEvent.KEYCODE_8;case "Digit9":return KeyEvent.KEYCODE_9;
 case "Space":return KeyEvent.KEYCODE_SPACE;case "Enter":return KeyEvent.KEYCODE_ENTER;case "Backspace":return KeyEvent.KEYCODE_DEL;case "Tab":return KeyEvent.KEYCODE_TAB;case "CapsLock":return KeyEvent.KEYCODE_CAPS_LOCK;case "Escape":return KeyEvent.KEYCODE_ESCAPE;case "ShiftLeft":return KeyEvent.KEYCODE_SHIFT_LEFT;case "ShiftRight":return KeyEvent.KEYCODE_SHIFT_RIGHT;case "ControlLeft":return KeyEvent.KEYCODE_CTRL_LEFT;case "ControlRight":return KeyEvent.KEYCODE_CTRL_RIGHT;case "AltLeft":return KeyEvent.KEYCODE_ALT_LEFT;case "AltRight":return KeyEvent.KEYCODE_ALT_RIGHT;case "MetaLeft":return KeyEvent.KEYCODE_META_LEFT;case "MetaRight":return KeyEvent.KEYCODE_META_RIGHT;case "ArrowUp":return KeyEvent.KEYCODE_DPAD_UP;case "ArrowDown":return KeyEvent.KEYCODE_DPAD_DOWN;case "ArrowLeft":return KeyEvent.KEYCODE_DPAD_LEFT;case "ArrowRight":return KeyEvent.KEYCODE_DPAD_RIGHT;case "Minus":return KeyEvent.KEYCODE_MINUS;case "Equal":return KeyEvent.KEYCODE_EQUALS;case "Comma":return KeyEvent.KEYCODE_COMMA;case "Period":return KeyEvent.KEYCODE_PERIOD;case "Slash":return KeyEvent.KEYCODE_SLASH;case "Semicolon":return KeyEvent.KEYCODE_SEMICOLON;case "Quote":return KeyEvent.KEYCODE_APOSTROPHE;case "BracketLeft":return KeyEvent.KEYCODE_LEFT_BRACKET;case "BracketRight":return KeyEvent.KEYCODE_RIGHT_BRACKET;case "Backslash":return KeyEvent.KEYCODE_BACKSLASH;case "Backquote":return KeyEvent.KEYCODE_GRAVE;case "ContextMenu":return KeyEvent.KEYCODE_MENU;default:return 0;}}
}