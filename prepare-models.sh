#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
w=app/src/main/assets/asr/whisper
y=app/src/main/assets/asr/yue
r=app/src/main/assets/asr/ru
mkdir -p "$w" "$y" "$r" app/libs
dir=$(mktemp -d)
trap 'rm -rf -- "$dir"' EXIT
curl -fL --retry 2 -o app/libs/sherpa-onnx-1.12.40.aar https://github.com/k2-fsa/sherpa-onnx/releases/download/v1.12.40/sherpa-onnx-1.12.40.aar
for f in tiny-decoder.int8.onnx tiny-encoder.int8.onnx tiny-tokens.txt; do
 curl -fL --retry 2 -o "$w/$f" "https://huggingface.co/csukuangfj/sherpa-onnx-whisper-tiny/resolve/main/$f"
done
p=sherpa-onnx-zipformer-cantonese-2024-03-13
curl -fL --retry 2 -o "$dir/$p.tar.bz2" "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/$p.tar.bz2"
for part in encoder decoder joiner; do tar -xOjf "$dir/$p.tar.bz2" "$p/$part-epoch-45-avg-35.int8.onnx" > "$y/$part.onnx"; done
tar -xOjf "$dir/$p.tar.bz2" "$p/tokens.txt" > "$y/tokens.txt"
for f in encoder.int8.onnx decoder.onnx joiner.int8.onnx tokens.txt; do
 curl -fL --retry 2 -o "$r/$f" "https://huggingface.co/csukuangfj/sherpa-onnx-zipformer-ru-int8-2025-04-20/resolve/641de8d322c05b9087ad2927ccda4bda3cccc159/$f"
done
sha256sum -c model-checksums.txt
