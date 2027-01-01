package ru.almador.charlietranslate;
public final class VoiceTranscriptSelfTest {
 private static void expect(String raw,String wanted){
  String actual=VoiceTranscript.confirmedText(raw);
  if(!actual.equals(wanted))throw new AssertionError(raw+": "+actual);
 }
 public static void main(String[] args){
  expect("F-f-f-f-f-f","");
  expect("<|en|>F–f–f–f","");
  expect("Э, э, э, э…",""); 
  expect("OK","OK");
  expect("Улица Примерная, 19. Второй этаж.","Улица Примерная, 19. Второй этаж.");
  expect("B, B, B, B is the answer","B, B, B, B is the answer");
  expect("101, 112","101, 112");
  expect("你好吗？","你好吗？");
  expect("ใช่","ใช่");
  expect("唔該","唔該");
  System.out.println("PASS: voice artifacts filtered, real short phrases preserved");
 }
}
