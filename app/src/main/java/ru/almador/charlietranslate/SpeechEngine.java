package ru.almador.charlietranslate;

import android.content.res.AssetManager;
import com.k2fsa.sherpa.onnx.*;
import java.util.LinkedHashMap;

final class SpeechEngine implements AutoCloseable {
 private final AssetManager assets;
 private final LinkedHashMap<String,OfflineRecognizer> cache=new LinkedHashMap<>(4,.75f,true);
 SpeechEngine(AssetManager assets){this.assets=assets;}
 OfflineRecognizer ready(String code) {
  OfflineRecognizer r=cache.get(code); if(r!=null)return r;
  if(cache.size()>=2){String first=cache.keySet().iterator().next();cache.remove(first).release();}
  OfflineModelConfig m=new OfflineModelConfig();
  m.setNumThreads(3);m.setDebug(false);m.setProvider("cpu");
  if(code.equals("yue")||code.equals("ru")){
   OfflineTransducerModelConfig y=new OfflineTransducerModelConfig();
   String path="asr/"+code+"/"; String suffix=code.equals("ru")?".int8.onnx":".onnx";
   y.setEncoder(path+"encoder"+suffix);y.setDecoder(path+"decoder.onnx");y.setJoiner(path+"joiner"+suffix);
   m.setTransducer(y);m.setTokens(path+"tokens.txt");
  } else {
   OfflineWhisperModelConfig w=new OfflineWhisperModelConfig();
   w.setEncoder("asr/whisper/tiny-encoder.int8.onnx");w.setDecoder("asr/whisper/tiny-decoder.int8.onnx");
   w.setLanguage(code);w.setTask("transcribe");w.setTailPaddings(-1);
   m.setWhisper(w);m.setTokens("asr/whisper/tiny-tokens.txt");
  }
  OfflineRecognizerConfig c=new OfflineRecognizerConfig();FeatureConfig f=new FeatureConfig();
  f.setSampleRate(16000);f.setFeatureDim(80);f.setDither(0);c.setFeatConfig(f);c.setModelConfig(m);c.setDecodingMethod("greedy_search");
  r=new OfflineRecognizer(assets,c);cache.put(code,r);return r;
 }
 record Piece(String text,String language) {}
 Piece decode(float[] pcm,String code){
  if(pcm==null||pcm.length<3200)return new Piece("","");
  OfflineRecognizer r=ready(code);OfflineStream s=r.createStream();
  try{s.acceptWaveform(pcm,16000);r.decode(s);OfflineRecognizerResult out=r.getResult(s);return new Piece(out.getText().strip(),out.getLang());}
  finally{s.release();}
 }
 public void close(){for(OfflineRecognizer r:cache.values())r.release();cache.clear();}
}
