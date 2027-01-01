"""Static wiring guard; does not replace Android UI or microphone tests."""
from pathlib import Path
src=(Path(__file__).parent.parent/'app/src/main/java/ru/almador/charlietranslate/MainActivity.java').read_text()
def section(start,end):
    return src.split(start,1)[1].split(end,1)[0]
assert 'v->confirmClearConversation()' in src
assert 'messages.isEmpty()?View.GONE:View.VISIBLE' in src
flow=section('void confirmClearConversation(){','LinearLayout sheet(')
assert 'back.setOnClickListener(v->closeSheet())' in flow
before, confirms=flow.split('clear.setOnClickListener')
assert 'messages.clear()' not in before
assert confirms.index('cancel(')<confirms.index('messages.clear()')<confirms.index('fillMessages(false)')
assert not any(x in confirms for x in ('prefs','readyModels','deleteDownloadedModel'))
assert 'jobs.incrementAndGet()' in section('void cancel(', 'void toggle(')
assert 'if(live(id))r.run()' in section('void post(', 'synchronized Translator')
print('clear conversation wiring passed')
