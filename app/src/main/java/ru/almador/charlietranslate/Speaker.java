package ru.almador.charlietranslate;

final class Speaker {
 // 2 = Russian reply, 1 = the selected peer, 0 = abstain.
 static int guess(String text,String peer){
  int cyr=0,latin=0,han=0,thai=0;
  for(int cp:text.codePoints().toArray()){
   Character.UnicodeScript s=Character.UnicodeScript.of(cp);
   if(s==Character.UnicodeScript.CYRILLIC)cyr++;
   else if(s==Character.UnicodeScript.LATIN)latin++;
   else if(s==Character.UnicodeScript.HAN)han++;
   else if(s==Character.UnicodeScript.THAI)thai++;
  }
  int other=peer.equals("en")?latin:peer.equals("th")?thai:han;
  int unselected=latin+han+thai-other;
  if(cyr>=2&&cyr>=other*1.35&&cyr>unselected)return 2;
  if(other>=(peer.equals("en")?2:1)&&other>=cyr*1.35&&other>unselected)return 1;
  return 0;
 }
 static String language(String tag){
  return tag==null?"":tag.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z]","");
 }
 static int confirm(String text,String tag,String peer){
  int direction=guess(text,peer);
  String language=language(tag);
  if(direction==2&&language.equals("ru"))return 2;
  if(direction==1&&(language.equals(peer)||peer.equals("yue")&&language.equals("zh")))return 1;
  return 0;
 }
 // The open-language pass sometimes attaches a different tag to genuinely English text.
 // Recover only when the explicit English decode independently returns the same
 // words and those words contain at least two distinct English cues.
 private static final java.util.Set<String> EN_CUES=java.util.Set.of(
   "yes","please","thank","you","would","could","should","where","when","what",
   "which","how","much","many","the","is","are","does","do","have","need","want",
   "included","tickets","train","last","leave","tomorrow","help","there","here");
 private static String englishWords(String text){
  if(text==null||!text.matches("[A-Za-z0-9\\p{P}\\p{Zs}\\s]+"))return "";
  return text.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]+"," ").strip();
 }
 static boolean looksEnglish(String text,String peer){
  if(!"en".equals(peer))return false;
  String words=englishWords(text);
  if(words.isEmpty())return false;
  java.util.Set<String> cues=new java.util.HashSet<>();
  for(String word:words.split(" "))if(EN_CUES.contains(word))cues.add(word);
  return cues.size()>=2;
 }
 static boolean agreesInEnglish(String first,String second,String peer){
  return looksEnglish(first,peer)&&englishWords(first).equals(englishWords(second));
 }
 static String normalizeYue(String s){return s.replace("唔該","請問").replace("冇","沒有").replace("喺","在").replace("邊度","哪裡").replace("幾多","多少").replace("我哋","我們").replace("佢哋","他們").replace("你哋","你們").replace("唔","不");}
}
