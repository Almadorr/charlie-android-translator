package ru.almador.charlietranslate;

import android.media.*;
import android.os.SystemClock;
import java.io.IOException;
import java.util.List;
import java.util.function.*;

final class MicCapture {
 static boolean headsetType(int type){return AudioOut.isHeadphones(type);}
 static AudioDeviceInfo input(AudioManager a,boolean ext){for(AudioDeviceInfo i:a.getDevices(AudioManager.GET_DEVICES_INPUTS))if(ext?headsetType(i.getType()):i.getType()==AudioDeviceInfo.TYPE_BUILTIN_MIC)return i;return null;}
 static boolean correct(AudioRecord r,AudioDeviceInfo target,boolean ext){
  AudioDeviceInfo d=r.getRoutedDevice();
  return d!=null&&d.getId()==target.getId()&&(ext?headsetType(d.getType()):d.getType()==AudioDeviceInfo.TYPE_BUILTIN_MIC);
 }
 static float[] next(AudioManager a,boolean external,BooleanSupplier live,Consumer<Float> levels)throws IOException{
  AudioRecord r=null;boolean changed=false,commMode=false;
  try{
   AudioDeviceInfo target=input(a,external);
   if(external&&(target==null||target.getType()==AudioDeviceInfo.TYPE_BLUETOOTH_SCO||target.getType()==AudioDeviceInfo.TYPE_BLE_HEADSET)){
    if(a.getMode()!=AudioManager.MODE_NORMAL)throw new IOException("Микрофон гарнитуры занят.");
    AudioDeviceInfo comm=null;for(AudioDeviceInfo d:a.getAvailableCommunicationDevices())if(headsetType(d.getType())){comm=d;break;}
    if(comm!=null){
     a.setMode(AudioManager.MODE_IN_COMMUNICATION);commMode=true;changed=a.setCommunicationDevice(comm);
     long until=SystemClock.elapsedRealtime()+1200;
     while(live.getAsBoolean()&&SystemClock.elapsedRealtime()<until){
      target=input(a,true);AudioDeviceInfo now=a.getCommunicationDevice();
      if(target!=null&&now!=null&&now.getId()==comm.getId())break;SystemClock.sleep(40);
     }
    }
   }
   if(!live.getAsBoolean())return null;
   if(target==null)throw new IOException(external?"Микрофон гарнитуры недоступен. Выбери телефон в настройках.":"Микрофон телефона недоступен.");
   int min=AudioRecord.getMinBufferSize(16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);
   if(min<=0)throw new IOException("Android не поддерживает запись с этого микрофона.");
   r=new AudioRecord.Builder().setAudioSource(commMode?MediaRecorder.AudioSource.VOICE_COMMUNICATION:MediaRecorder.AudioSource.VOICE_RECOGNITION)
    .setAudioFormat(new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(16000).setChannelMask(AudioFormat.CHANNEL_IN_MONO).build())
    .setBufferSizeInBytes(Math.max(min,6400)).build();
   if(r.getState()!=AudioRecord.STATE_INITIALIZED||!r.setPreferredDevice(target))throw new IOException("Не удалось выбрать микрофон.");
   r.startRecording();PhraseGate gate=new PhraseGate();
   short[] block=new short[PhraseGate.FRAME];int off=0,checked=0;long started=SystemClock.elapsedRealtime(),lastLevel=0;
   while(live.getAsBoolean()){
    int count=r.read(block,off,block.length-off,AudioRecord.READ_BLOCKING);
    if(count<=0)throw new IOException("Android прервал запись.");
    if(!live.getAsBoolean())return null;
    if(!correct(r,target,external)){
     if(checked>0||SystemClock.elapsedRealtime()-started>1300)throw new IOException("Android переключил микрофон. Запись остановлена.");
     off=0;continue;
    }
    off+=count;if(off<block.length)continue;off=0;
    if(++checked<4)continue;
    long now=SystemClock.elapsedRealtime();
    if(now-lastLevel>=40){levels.accept(PhraseGate.rms(block,block.length));lastLevel=now;}
    float[] piece=gate.accept(block);if(piece!=null&&piece.length>0)return piece;
   }
   return null;
  }catch(SecurityException|IllegalArgumentException|IllegalStateException e){throw new IOException("Выбранный микрофон недоступен.",e);}
  finally{
   if(r!=null){try{r.stop();}catch(RuntimeException ignored){}r.release();}
   if(changed)a.clearCommunicationDevice();
   if(commMode&&a.getMode()==AudioManager.MODE_IN_COMMUNICATION)a.setMode(AudioManager.MODE_NORMAL);
  }
 }
}
