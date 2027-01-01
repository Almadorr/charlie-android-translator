from pathlib import Path
src=(Path(__file__).resolve().parents[1]/"app/src/main/java/ru/almador/charlietranslate/MainActivity.java").read_text()
assert 'peerMic.setOnClickListener(v->togglePeer())' in src
assert 'requestSession(OTHER);' in src
assert 'String code=who==AUTO?"":who==OTHER?LANG[lang]:"ru";' in src
assert 'boolean isIncoming=speaker==OTHER,toHeadset=isIncoming?inHead:outHead;' in src
assert 'speaker==0&&Speaker.looksEnglish(phrase,LANG[lang])' in src
assert 'Speaker.agreesInEnglish(phrase,english,LANG[lang])){phrase=english;speaker=OTHER;}' in src
assert 'from=incoming?peer:"ru",to=incoming?"ru":peer' in src
assert 'if(!live(id))return;\n    long elapsed=' in src
print("PASS: English button, scoped auto-recovery, Russian target, explicit sound route and cancellation guard")
