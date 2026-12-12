# v0.8.9 — merged monolith: Node backend + python voice pipeline in one service.
# Debian base (not alpine): onnxruntime ships no musl wheels, and the voice
# pipeline is a hard requirement of this image.

FROM docker.io/library/node:24.22.3-bookworm-slim AS node

RUN apt-get update \
    && apt-get upgrade -y \
    && apt-get install -y --no-install-recommends \
       bash gosu curl ca-certificates \
       python3 python3-venv python3-pip \
       libsndfile1 \
       libjemalloc2 \
    && rm -rf /var/lib/apt/lists/*

# jemalloc for the node process
ENV LD_PRELOAD=/usr/lib/x86_64-linux-gnu/libjemalloc.so.2
# Disable dependency installation analytics before any npm lifecycle scripts run.
ENV SCARF_ANALYTICS=false

# uv for extended MCP support
COPY --from=ghcr.io/astral-sh/uv:0.9.5-python3.12-bookworm-slim /usr/local/bin/uv /usr/local/bin/uvx /bin/
RUN uv --version

# Set configurable max-old-space-size with default
ARG NODE_MAX_OLD_SPACE_SIZE=6144
ARG NPM_CI_TIMEOUT_SECONDS=1500
ARG NPM_CI_ATTEMPTS=2

RUN mkdir -p /app && chown node:node /app
WORKDIR /app

USER node

COPY --chown=node:node package.json package-lock.json ./
COPY --chown=node:node api/package.json ./api/package.json
COPY --chown=node:node client/package.json ./client/package.json
COPY --chown=node:node packages/data-provider/package.json ./packages/data-provider/package.json
COPY --chown=node:node packages/data-schemas/package.json ./packages/data-schemas/package.json
COPY --chown=node:node packages/api/package.json ./packages/api/package.json
COPY --chown=node:node vendor/code ./vendor/code
COPY --chown=node:node packages/chat/package.json ./packages/chat/package.json

RUN \
    touch .env ; \
    mkdir -p /app/logs /app/uploads /app/skill /app/data ; \
    chmod 1777 /app/data ; \
    npm config set fetch-retry-maxtimeout 600000 ; \
    npm config set fetch-retries 5 ; \
    npm config set fetch-retry-mintimeout 15000 ; \
    attempt=1 ; \
    until timeout "$NPM_CI_TIMEOUT_SECONDS" npm ci --no-audit ; do \
        status=$? ; \
        if [ "$attempt" -ge "$NPM_CI_ATTEMPTS" ]; then \
            exit "$status" ; \
        fi ; \
        echo "npm ci --no-audit failed with exit code $status; retrying attempt $((attempt + 1))/$NPM_CI_ATTEMPTS" ; \
        attempt=$((attempt + 1)) ; \
        npm cache clean --force || true ; \
        sleep 10 ; \
    done

COPY --chown=node:node . .

ARG VITE_MCP_SANDBOX_URL=
RUN \
    NODE_OPTIONS="--max-old-space-size=${NODE_MAX_OLD_SPACE_SIZE}" npm run build:data-provider && \
    npm run build:data-schemas && \
    npm run build:api && \
    npm run build:client-package && \
    npm run build:chat && \
    npm prune --omit=dev --no-audit --no-fund && \
    npm cache clean --force

# ---- voice pipeline: python venv + models baked at build time ----
# Models never go through git (size); they are
# downloaded inside the image build. Testing/beta images only.
USER root
RUN python3 -m venv /srv/venv \
    && /srv/venv/bin/pip install --no-cache-dir --upgrade pip \
    && /srv/venv/bin/pip install --no-cache-dir -r /app/voice-service/requirements.txt \
    && /srv/venv/bin/python -m spacy download en_core_web_sm \
    && mkdir -p /srv/voice \
    && cp -r /app/voice-service/app /srv/voice/app \
    && cp /app/voice-service/fetch-models.sh /srv/voice/ \
    && cd /srv/voice \
    && sh fetch-models.sh \
    && chown -R node:node /srv

# Optional build metadata surfaced in Settings -> About for support triage.
ARG BUILD_COMMIT=
ARG BUILD_BRANCH=
ARG BUILD_DATE=
ENV BUILD_COMMIT=${BUILD_COMMIT}
ENV BUILD_BRANCH=${BUILD_BRANCH}
ENV BUILD_DATE=${BUILD_DATE}

# Node API setup
USER root
RUN rm -rf /app/client/public/images && \
    ln -s /app/uploads/images /app/client/public/images && \
    cp /app/utils/docker/entrypoint.sh /usr/local/bin/pico-entrypoint && \
    chmod 755 /usr/local/bin/pico-entrypoint
ENTRYPOINT ["/usr/local/bin/pico-entrypoint"]
EXPOSE 3080
ENV HOST=0.0.0.0 \
    SERVE_FRONTEND=false \
    VOICE_PIPELINE=true \
    VOICE_INTERNAL_PORT=8189 \
    LAZY_MODELS=true \
    IDLE_UNLOAD_SECONDS=1200 \
    MAX_CONCURRENT_TURNS=12 \
    MODEL_THREADS=3 \
    AUDIO_ENCODING=pcm16 \
STT_SERVER_ENABLED=false \
    EXPRESSION_REWRITE=true \
    EXPRESSION_TIMEOUT_MS=2000 \
    PLAYBACK_PREBUFFER_MS=400 \
    WARM_EXTEND_SECONDS=1200 \
    VOICE_DIAG_LOG=false \
    TASK_INTENT_ENABLED=false \
    WHISPER_MODEL_SIZE=small \
    WHISPER_CACHE_DIR=/srv/voice/models/whisper \
    WHISPER_THREADS=2
CMD ["npm", "run", "backend"]
