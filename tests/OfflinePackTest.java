package ru.almador.charlietranslate;
import java.util.Set;
class OfflinePackTest {
 private static void must(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){
  must(OfflinePack.peerModel("yue").equals("zh"));
  must(OfflinePack.peerModel("zh").equals("zh"));
  must(!OfflinePack.ready(Set.of("zh"),"yue"));
  must(!OfflinePack.ready(Set.of("ru"),"th"));
  must(OfflinePack.ready(Set.of("ru"),"en"));
  must(OfflinePack.ready(Set.of("ru","zh"),"yue"));
  must(OfflinePack.ready(Set.of("ru","zh"),"zh"));
  must(!OfflinePack.ready(Set.of("ru","zh"),"th"));
  must(OfflinePack.ready(Set.of("ru","th"),"th"));
  System.out.println("PASS: per-language models, Russian dependency, shared Chinese package, built-in English.");
 }
}
