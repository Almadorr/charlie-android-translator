package ru.almador.charlietranslate;

import java.util.regex.Pattern;

final class VoiceTranscript {
 private static final Pattern MARKER=Pattern.compile("(?s)<\\|.*?\\|>");
 // Repeated single-letter fragments are a decoder artifact, not a basis for routing.
 // Use the entire utterance, so "B, B, B, B is the answer" is preserved.
 private static final Pattern FRAGMENT=Pattern.compile(
   "^[\\p{P}\\s]*([A-Za-zА-Яа-яЁё])(?:[\\p{Pd}.,!?\\s]+\\1){3,}[\\p{P}\\s]*$",
   Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE);
 private VoiceTranscript(){}
 static String confirmedText(String text){
  if(text==null)return "";
  String plain=MARKER.matcher(text).replaceAll("").strip();
  if(FRAGMENT.matcher(plain).matches())return "";
  return plain;
 }
}
