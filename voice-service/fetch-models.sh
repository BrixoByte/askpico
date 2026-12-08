#!/bin/sh
# Download the TTS model files. Run once per machine/image build.
# Licenses: Kokoro-82M Apache-2.0 (commercial OK); MMS-TTS-urd CC-BY-NC-4.0
# (NON-COMMERCIAL — testing only, temporary until the trained Pico voice).
set -e
mkdir -p models/kokoro models/mms-tts-urd

curl -fL --retry 2 -o models/kokoro/kokoro-v1.0.fp16.onnx \
  "https://github.com/thewh1teagle/kokoro-onnx/releases/download/model-files-v1.0/kokoro-v1.0.fp16.onnx"
curl -fL --retry 2 -o models/kokoro/voices-v1.0.bin \
  "https://github.com/thewh1teagle/kokoro-onnx/releases/download/model-files-v1.0/voices-v1.0.bin"
curl -fL --retry 2 -o models/kokoro/tokenizer.json \
  "https://huggingface.co/onnx-community/Kokoro-82M-v1.0-ONNX/resolve/main/tokenizer.json"

curl -fL --retry 2 -o models/mms-tts-urd/model.onnx \
  "https://huggingface.co/obaidasiaone/mms-tts-urd-onnx/resolve/main/onnx/model.onnx"
curl -fL --retry 2 -o models/mms-tts-urd/vocab.json \
  "https://huggingface.co/obaidasiaone/mms-tts-urd-onnx/resolve/main/vocab.json"
curl -fL --retry 2 -o models/mms-tts-urd/config.json \
  "https://huggingface.co/obaidasiaone/mms-tts-urd-onnx/resolve/main/config.json"

echo "models fetched"
