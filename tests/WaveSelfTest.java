package ru.almador.charlietranslate;
import java.io.*;
public class WaveSelfTest {
 static void l16(DataOutputStream d,int x)throws IOException{d.writeByte(x);d.writeByte(x>>8);}
 static void l32(DataOutputStream d,int x)throws IOException{l16(d,x);l16(d,x>>16);}
 static void same(boolean b){if(!b)throw new AssertionError();}
 static File sample(int format,int bits,int size,int x)throws IOException{
  File f=File.createTempFile("charlie-wave-", ".wav"); f.deleteOnExit();
  try(DataOutputStream d=new DataOutputStream(new FileOutputStream(f))){
   d.writeBytes("RIFF"); l32(d,36+size); d.writeBytes("WAVEfmt ");l32(d,16);
   l16(d,format);l16(d,1);l32(d,16000);l32(d,16000*bits/8);l16(d,bits/8);l16(d,bits);
   d.writeBytes("data");l32(d,size);if(bits==32)l32(d,x);else l16(d,x);
  }return f;
 }
 public static void main(String[] args)throws Exception{
  Wave p=Wave.read(sample(1,16,2,0x10fe));
  same(p.sampleRate==16000&&p.channels==1&&p.pcm.length==2&&(p.pcm[0]&255)==254&&p.pcm[1]==16);
  p=Wave.read(sample(3,32,4,Float.floatToIntBits(.5f)));
  same(p.pcm.length==2&&(p.pcm[0]&255)==0&&p.pcm[1]==64);
  try{Wave.read(sample(1,16,4,0));throw new AssertionError("truncated");}catch(IOException expected){}
  try{Wave.read(sample(2,16,2,0));throw new AssertionError("compressed");}catch(IOException expected){}
  File tone=File.createTempFile("charlie-tone-", ".wav");tone.deleteOnExit();Wave.writeTest(tone);
  Wave check=Wave.read(tone);
  same(check.sampleRate==16000&&check.channels==1&&check.pcm.length==12800);
  boolean nonzero=false;for(byte b:check.pcm)nonzero|=b!=0;same(nonzero);
  System.out.println("PASS: PCM16, float32, truncated and unsupported WAV, test tone");
 }
}

