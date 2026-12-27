FROM python:3.15-slim AS build
COPY --from=ghcr.io/astral-sh/uv:0.12.5 /uv /bin/uv
WORKDIR /app
COPY pyproject.toml uv.lock ./
# Il venv deve puntare al Python dell'immagine, che è lo stesso dello stadio finale
RUN UV_PYTHON_DOWNLOADS=never uv sync --frozen --no-dev

FROM python:3.15-slim
WORKDIR /app
COPY --from=build /app/.venv .venv
COPY jobtracker_mcp jobtracker_mcp
ENV PATH="/app/.venv/bin:$PATH"
USER nobody
CMD ["python", "-m", "jobtracker_mcp"]
