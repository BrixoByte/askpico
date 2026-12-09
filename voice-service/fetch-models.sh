#!/bin/sh
# Download the TTS model files. Run once per machine/image build.
# License: Kokoro-82M Apache-2.0 (commercial OK). English-only pipeline.
set -e
mkdir -p models/kokoro

curl -fL --retry 2 -o models/kokoro/kokoro-v1.0.fp16.onnx \
  "https://github.com/thewh1teagle/kokoro-onnx/releases/download/model-files-v1.0/kokoro-v1.0.fp16.onnx"
curl -fL --retry 2 -o models/kokoro/voices-v1.0.bin \
  "https://github.com/thewh1teagle/kokoro-onnx/releases/download/model-files-v1.0/voices-v1.0.bin"
curl -fL --retry 2 -o models/kokoro/tokenizer.json \
  "https://huggingface.co/onnx-community/Kokoro-82M-v1.0-ONNX/resolve/main/tokenizer.json"


echo "models fetched"
