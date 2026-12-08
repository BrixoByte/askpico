# Pico voice TTS service — standalone Railway service image.
# CPU only. No espeak-ng, no system TTS, no GPU anything.
#
# Model files are NOT baked into the image: they download at first start
# into a mounted volume (or bake them here later once licenses are final —
# the Urdu MMS model is CC-BY-NC and must never ship to production users).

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
# Models download at image build time (never committed to git). The Urdu
# MMS model is CC-BY-NC — staging/testing images only.
RUN sh fetch-models.sh

ENV PORT=8080 \
    MODEL_THREADS=1 \
    AUDIO_ENCODING=ogg-opus \
    URDU_MODEL_TEMPORARY=true

EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=120s \
    CMD curl -fsS "http://localhost:${PORT}/health" || exit 1

CMD ["sh", "-c", "uvicorn app.main:app --host 0.0.0.0 --port ${PORT} --workers 1"]
