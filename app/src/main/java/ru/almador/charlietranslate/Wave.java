package ru.almador.charlietranslate;

import java.io.*;

final class Wave {
 final int sampleRate,channels;
 final byte[] pcm;
 private Wave(int s,int c,byte[] b){sampleRate=s;channels=c;pcm=b;}
 static void write16(DataOutputStream d,int x)throws IOException{d.writeByte(x);d.writeByte(x>>8);}
 static void write32(DataOutputStream d,int x)throws IOException{write16(d,x);write16(d,x>>16);}
 static void writeTest(File f)throws IOException{
  int hz=16000,samples=6400;
  try(DataOutputStream d=new DataOutputStream(new FileOutputStream(f))){
   d.writeBytes("RIFF");write32(d,36+samples*2);d.writeBytes("WAVEfmt ");write32(d,16);
   write16(d,1);write16(d,1);write32(d,hz);write32(d,hz*2);write16(d,2);write16(d,16);
   d.writeBytes("data");write32(d,samples*2);
   for(int i=0;i<samples;i++){double a=Math.min(1,Math.min(i,samples-1-i)/240.0);write16(d,(int)(3500*a*Math.sin(2*Math.PI*520*i/hz)));}
  }
 }
 static int le16(RandomAccessFile r)throws IOException{return r.readUnsignedByte()|r.readUnsignedByte()<<8;}
 static long le32(RandomAccessFile r)throws IOException{return (long)le16(r)|((long)le16(r)<<16);}
 static Wave read(File f)throws IOException{
  try(RandomAccessFile r=new RandomAccessFile(f,"r")){
   if(r.length()<44||r.readInt()!=0x52494646)throw new IOException("RIFF");
   long end=8+le32(r);if(end>r.length()||r.readInt()!=0x57415645)throw new IOException("WAVE");
   int rate=0,channels=0,bits=0,encoding=0;long data=-1,count=0;
   while(r.getFilePointer()+8<=end){
    int tag=r.readInt();long len=le32(r),from=r.getFilePointer();if(from+len>end)throw new IOException("size");
    if(tag==0x666d7420&&len>=16){encoding=le16(r);channels=le16(r);rate=(int)le32(r);le32(r);le16(r);bits=le16(r);}
    if(tag==0x64617461){data=from;count=len;}
    r.seek(from+len+(len%2));
   }
   if((encoding!=1||bits!=16)&&(encoding!=3||bits!=32))throw new IOException("unsupported encoding");
   if(rate<8000||rate>96000||(channels!=1&&channels!=2)||data<0||count<=0||count>12000000||count%(channels*(bits/8))!=0)throw new IOException("format");
   r.seek(data);
   byte[] pcm=new byte[(int)count/(bits/16)];
   if(bits==16)r.readFully(pcm);else for(int i=0;i<pcm.length;i+=2){float v=Float.intBitsToFloat((int)le32(r));int s=Math.round(Math.max(-1f,Math.min(1f,v))*32767);pcm[i]=(byte)s;pcm[i+1]=(byte)(s>>8);}
   return new Wave(rate,channels,pcm);
  }
 }
}

