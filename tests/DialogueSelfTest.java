package ru.almador.charlietranslate;

public final class DialogueSelfTest {
 static void check(boolean value){if(!value)throw new AssertionError();}
 public static void main(String[] args) {
  check(Speaker.guess("Нам два билета","zh")==2);
  check(Speaker.guess("请问，去绥芬河的火车从哪里检票？","zh")==1);
  check(Speaker.guess("唔該，你哋幾多位？","yue")==1);
  check(Speaker.guess("ขอใบเสร็จด้วยครับ","th")==1);
  check(Speaker.guess("Is breakfast included?","en")==1);
  check(Speaker.guess("123","en")==0);
  check(Speaker.guess("Is breakfast included?","th")==0);
  check(Speaker.guess("Да okay","en")==1);
  check(Speaker.confirm("Нам два билета","<|ru|>","zh")==2);
  check(Speaker.confirm("Нам два билета","zh","zh")==0);
  check(Speaker.confirm("唔該，你哋幾多位？","zh","yue")==1);
  check(Speaker.confirm("Is breakfast included?","","en")==0);
  check(Speaker.agreesInEnglish("Yes, please", "Yes, please.", "en"));
  check(Speaker.agreesInEnglish("WHERE is the train station?", "where is the train station", "en"));
  check(!Speaker.agreesInEnglish("Hello", "Thank you.", "en"));
  check(!Speaker.agreesInEnglish("Terima kasih.", "Thank you.", "en"));
  check(!Speaker.agreesInEnglish("Merci beaucoup.", "Merci beaucoup.", "en"));
  check(!Speaker.agreesInEnglish("please please", "please please", "en"));
  check(!Speaker.agreesInEnglish("the", "the", "en"));
  check(!Speaker.agreesInEnglish("yes пожалуйста please", "yes please", "en"));
  check(!Speaker.agreesInEnglish("Yes please", "Yes please", "th"));
  PhraseGate gate=new PhraseGate();
  short[] quiet=new short[PhraseGate.FRAME],voice=new short[PhraseGate.FRAME];
  java.util.Arrays.fill(voice,(short)2100);
  for(int n=0;n<400;n++)check(gate.accept(quiet)==null);
  for(int n=0;n<20;n++)check(gate.accept(voice)==null);
  float[] p=null;for(int n=0;n<PhraseGate.PAUSE;n++)p=gate.accept(quiet);
  check(p!=null&&p.length>PhraseGate.RATE*.4);
  for(int n=0;n<250;n++)check(gate.accept(quiet)==null);
  // A pause inside a sentence is not an utterance boundary.
  for(int n=0;n<100;n++)check(gate.accept(voice)==null);
  for(int n=0;n<22;n++)check(gate.accept(quiet)==null);
  for(int n=0;n<90;n++)check(gate.accept(voice)==null);
  float[] longPhrase=null;
  for(int n=0;n<PhraseGate.PAUSE;n++)longPhrase=gate.accept(quiet);
  check(longPhrase!=null&&longPhrase.length>PhraseGate.RATE*4);
  int at=0;for(int n=1;n<PhraseGate.MAX+15;n++)if(gate.accept(voice)!=null){at=n;break;}
  check(at>=PhraseGate.MAX-PhraseGate.PRE&&at<=PhraseGate.MAX+3);
  System.out.println("PASS: conversation direction, unsupported speech, silence, endpoint, sustained speech bound");
 }
}
