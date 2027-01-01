package ru.almador.charlietranslate;

import java.util.Arrays;

final class PhraseGate {
 static final int RATE=16000, FRAME=320;
 // 20 ms frames. Keep ordinary replies fast but do not cut at 2.64 seconds.
 static final int MAX=320, PAUSE=25, PRE=12, MIN_VOICE=7, TAIL=8;
 private final float[] prefix=new float[FRAME*PRE], buf=new float[FRAME*(MAX+PRE+2)];
 private int ring,pre,frames,voiced,gap,onset;
 private double noise=.0020;
 private boolean speaking;
 static float rms(short[] a,int n){double s=0;for(int i=0;i<n;i++){double x=a[i]/32768.;s+=x*x;}return n==0?0:(float)Math.sqrt(s/n);}
 float[] accept(short[] pcm){
  float level=rms(pcm,FRAME);
  boolean loud=level>Math.max(.006,noise*2.7+.001);
  if(!speaking){
   for(int i=0;i<FRAME;i++)prefix[ring*FRAME+i]=pcm[i]/32768f;
   ring=(ring+1)%PRE;pre=Math.min(PRE,pre+1);
   if(loud)onset++;else{onset=0;noise=.98*noise+.02*level;}
   if(onset>=3){
    speaking=true;voiced=onset;gap=0;frames=pre;
    for(int f=0;f<pre;f++)System.arraycopy(prefix,((ring-pre+f+PRE)%PRE)*FRAME,buf,f*FRAME,FRAME);
   }
   return null;
  }
  int i=frames++*FRAME;for(int j=0;j<FRAME;j++)buf[i+j]=pcm[j]/32768f;
  if(loud){voiced++;gap=0;}else gap++;
  if(gap<PAUSE&&frames<MAX)return null;
  float[] result=voiced>=MIN_VOICE?Arrays.copyOf(buf,(frames-Math.max(0,gap-TAIL))*FRAME):new float[0];
  speaking=false;voiced=gap=onset=frames=pre=ring=0;
  return result;
 }
}
