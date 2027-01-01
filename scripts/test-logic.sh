#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
classes=$(mktemp -d)
trap 'rm -rf -- "$classes"' EXIT
src=app/src/main/java/ru/almador/charlietranslate
javac --release 17 -d "$classes" "$src"/{Speaker,PhraseGate,VoiceTranscript,OfflinePack,Wave}.java tests/{DialogueSelfTest,VoiceTranscriptSelfTest,OfflinePackTest,WaveSelfTest,EnglishReplayCheck}.java
for c in DialogueSelfTest VoiceTranscriptSelfTest OfflinePackTest WaveSelfTest; do java -cp "$classes" "ru.almador.charlietranslate.$c"; done
python3 tests/clear_conversation_contract.py
python3 tests/english_direction_contract.py
