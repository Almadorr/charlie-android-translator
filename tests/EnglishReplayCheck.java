package ru.almador.charlietranslate;

import java.nio.file.*;

public final class EnglishReplayCheck {
 public static void main(String[] args) throws Exception {
  int before=0, after=0, count=0;
  boolean knownRecovery=false;
  for(String row:Files.readAllLines(Path.of(args[0]))) {
   String[] f=row.split("\t",-1);
   int incumbent=Speaker.confirm(f[2],f[1],"en");
   int next=incumbent==0&&Speaker.agreesInEnglish(f[2],f[3],"en")?1:incumbent;
   count++;
   if(incumbent==1)before++;
   if(next==1)after++;
   if(f[0].equals("yesplease_slt.wav"))knownRecovery=incumbent==0&&next==1;
  }
  if(!knownRecovery||count!=12||after<=before)throw new AssertionError("Missing intended recovery");
  System.out.printf("PASS: fixed-model synthetic replay, English-direction decisions %d → %d of %d; not word accuracy%n",before,after,count);
 }
}
