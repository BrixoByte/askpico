# Pico voice TTS service — standalone Railway service image.
# CPU only. No espeak-ng, no system TTS, no GPU anything.
#
# Model files download at image build time (Kokoro, Apache-2.0 — commercial OK).

FROM python:3.12-slim

ENV PYTHONUNBUFFERED=1 \
    PYTHONDONTWRITEBYTECODE=1 \
    PIP_NO_CACHE_DIR=1

WORKDIR /srv

# libsndfile runtime for soundfile (Opus-in-Ogg writing).
RUN apt-get update \
    && apt-get install -y --no-install-recommends libsndfile1 curl \
    && rm -rf /var/lib/apt/lists/*

COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt \
    && python -m spacy download en_core_web_sm

COPY app ./app
COPY tests ./tests
COPY fetch-models.sh .
# Models download at image build time (never committed to git).
RUN sh fetch-models.sh

ENV PORT=8080 \
    MODEL_THREADS=1 \
    AUDIO_ENCODING=pcm16

EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=120s \
    CMD curl -fsS "http://localhost:${PORT}/health" || exit 1

CMD ["sh", "-c", "uvicorn app.main:app --host 0.0.0.0 --port ${PORT} --workers 1"]
