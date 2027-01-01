package ru.almador.charlietranslate;

import java.util.Set;

final class OfflinePack {
 static String peerModel(String code){return "yue".equals(code)?"zh":code;}
 static boolean ready(Set<String> models,String code){
  String peer=peerModel(code);
  return models.contains("ru") && ("en".equals(peer) || models.contains(peer));
 }
}
