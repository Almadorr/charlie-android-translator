package ru.almador.charlietranslate;

import android.media.*;
import android.os.SystemClock;
import java.io.*;
import java.util.function.BooleanSupplier;

final class AudioOut {
 static boolean isHeadphones(int t){
  return t==AudioDeviceInfo.TYPE_BLUETOOTH_A2DP||t==AudioDeviceInfo.TYPE_BLUETOOTH_SCO||t==AudioDeviceInfo.TYPE_BLE_HEADSET||t==AudioDeviceInfo.TYPE_HEARING_AID||t==AudioDeviceInfo.TYPE_WIRED_HEADPHONES||t==AudioDeviceInfo.TYPE_WIRED_HEADSET||t==AudioDeviceInfo.TYPE_USB_HEADSET;
 }
 static AudioDeviceInfo headphones(AudioManager a){
  AudioDeviceInfo backup=null;
  for(AudioDeviceInfo d:a.getDevices(AudioManager.GET_DEVICES_OUTPUTS)){
   if(!isHeadphones(d.getType()))continue;
   if(d.getType()==AudioDeviceInfo.TYPE_BLUETOOTH_A2DP||d.getType()==AudioDeviceInfo.TYPE_BLE_HEADSET)return d;
   backup=d;
  }return backup;
 }
 static AudioDeviceInfo speaker(AudioDeviceInfo[] ds){for(AudioDeviceInfo d:ds)if(d.getType()==AudioDeviceInfo.TYPE_BUILTIN_SPEAKER)return d;return null;}
 static boolean at(AudioTrack t,AudioDeviceInfo dst){
  if(android.os.Build.VERSION.SDK_INT>=36){
   try{
    Object r=AudioRouting.class.getMethod("getRoutedDevices").invoke(t);
    if(!(r instanceof java.util.List<?> routes)||routes.size()!=1)return false;
    return routes.get(0) instanceof AudioDeviceInfo current&&current.getId()==dst.getId();
   }catch(ReflectiveOperationException e){return false;}
  }
  AudioDeviceInfo current=t.getRoutedDevice();return current!=null&&current.getId()==dst.getId();
 }
 static boolean play(AudioManager a,File f,boolean incoming,BooleanSupplier live)throws IOException{
  Wave w=Wave.read(f);AudioDeviceInfo target=incoming?headphones(a):speaker(a.getDevices(AudioManager.GET_DEVICES_OUTPUTS));
  if(target==null||!live.getAsBoolean())return false;
  if(route(w,target,AudioAttributes.USAGE_MEDIA,live))return true;
  if(incoming||!live.getAsBoolean()||a.getMode()!=AudioManager.MODE_NORMAL)return false;
  AudioDeviceInfo comm=speaker(a.getAvailableCommunicationDevices().toArray(new AudioDeviceInfo[0]));
  if(comm==null)return false;
  boolean changed=false;
  try{
   a.setMode(AudioManager.MODE_IN_COMMUNICATION);
   changed=a.setCommunicationDevice(comm);
   if(!changed)return false;
   return route(w,comm,AudioAttributes.USAGE_VOICE_COMMUNICATION,live);
  }catch(RuntimeException e){return false;}
  finally{
   if(changed){
    a.clearCommunicationDevice();
   }
   if(a.getMode()==AudioManager.MODE_IN_COMMUNICATION)a.setMode(AudioManager.MODE_NORMAL);
  }
 }
 static boolean route(Wave w,AudioDeviceInfo dst,int usage,BooleanSupplier live){
  int cm=w.channels==1?AudioFormat.CHANNEL_OUT_MONO:AudioFormat.CHANNEL_OUT_STEREO;
  int min=AudioTrack.getMinBufferSize(w.sampleRate,cm,AudioFormat.ENCODING_PCM_16BIT);
  if(min<=0)return false;int frame=w.channels*2;
  final int maxBlock=Math.max(frame,w.sampleRate/100*frame);
  AudioTrack track=null;
  try{
   track=new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder().setUsage(usage).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
    .setAudioFormat(new AudioFormat.Builder().setSampleRate(w.sampleRate).setChannelMask(cm).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
    .setTransferMode(AudioTrack.MODE_STREAM).setBufferSizeInBytes(Math.max(min,maxBlock*4)).build();
   final AudioTrack t=track;
   if(!t.setPreferredDevice(dst))return false;
   t.setVolume(0);t.play();
   byte[] silence=new byte[maxBlock];
   long begin=SystemClock.elapsedRealtime();
   long good=0;
   while(live.getAsBoolean()&&SystemClock.elapsedRealtime()-begin<1150){
    long now=SystemClock.elapsedRealtime();
    if(at(t,dst)){if(good==0)good=now;else if(now-good>=115)break;}else good=0;
    t.write(silence,0,silence.length,AudioTrack.WRITE_NON_BLOCKING);SystemClock.sleep(10);
   }
   if(good==0||SystemClock.elapsedRealtime()-good<115||!live.getAsBoolean()||!at(t,dst))return false;
   // Mute and flush on a routing change; poll too, including before any spoken sample is queued.
   final boolean[] lost={false};
   final AudioRouting.OnRoutingChangedListener listener=routing->{if(!at(t,dst)){synchronized(lost){lost[0]=true;}try{t.setVolume(0);}catch(RuntimeException ignored){}}};
   t.addOnRoutingChangedListener(listener,new android.os.Handler(android.os.Looper.getMainLooper()));
   try{
    if(!at(t,dst))return false;t.setVolume(1f);
    int sent=0, baseline=t.getPlaybackHeadPosition();
    long until=SystemClock.elapsedRealtime()+w.pcm.length*1000L/(w.sampleRate*frame)+4500L;
    while(live.getAsBoolean()&&SystemClock.elapsedRealtime()<until){
     synchronized(lost){if(lost[0])return false;}
     if(!at(t,dst))return false;
     if(sent<w.pcm.length){
      int n=t.write(w.pcm,sent,Math.min(maxBlock,w.pcm.length-sent),AudioTrack.WRITE_NON_BLOCKING);
      if(n<0)return false;sent+=n;
     }else if(Integer.toUnsignedLong(t.getPlaybackHeadPosition()-baseline)>=w.pcm.length/frame+maxBlock/frame*2L){
      return true;
     }else{
      t.write(silence,0,silence.length,AudioTrack.WRITE_NON_BLOCKING);
     }
     SystemClock.sleep(7);
    }
    return false;
   }finally{t.removeOnRoutingChangedListener(listener);}
  }catch(RuntimeException e){return false;}
  finally{if(track!=null){try{track.setVolume(0);track.pause();track.flush();}catch(RuntimeException ignored){}track.release();}}
 }
}

