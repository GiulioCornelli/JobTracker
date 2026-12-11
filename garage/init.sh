#!/usr/bin/env bash
# Inizializza Garage (layout, bucket, chiave document-service). Rieseguibile.
# Va lanciato dalla radice o da qualsiasi cartella: usa il compose della radice.
set -euo pipefail
cd "$(dirname "$0")/.."

# GARAGE_BUCKET: variabile d'ambiente, poi .env, poi default "documents"
BUCKET="${GARAGE_BUCKET:-$(grep -E '^GARAGE_BUCKET=.+' .env 2>/dev/null | tail -1 | cut -d= -f2- | tr -d "\"'" || true)}"
BUCKET="${BUCKET:-documents}"
KEY_NAME=document-service

g() { docker compose exec -T garage /garage "$@"; }

# Layout: assegna il nodo solo se il layout è ancora vuoto
LAYOUT=$(g layout show 2>&1 || true)
if [[ "$LAYOUT" == *"No nodes"* ]]; then
  NODE_ID=$(g node id -q | cut -d@ -f1)
  g layout assign -z dc1 -c 10G "$NODE_ID"
  g layout apply --version 1
else
  echo "Layout già configurato."
fi

g bucket info "$BUCKET" >/dev/null 2>&1 || g bucket create "$BUCKET"
if g key info "$KEY_NAME" >/dev/null 2>&1; then
  echo "Chiave $KEY_NAME già esistente (la secret non è più recuperabile: ricreala se l'hai persa)."
else
  g key create "$KEY_NAME"
fi
g bucket allow --read --write --owner "$BUCKET" --key "$KEY_NAME"

echo
echo "Copia GARAGE_ACCESS_KEY_ID (Key ID) e GARAGE_SECRET_ACCESS_KEY (Secret key) stampati sopra nel .env della radice (Docker Compose); in document-service/.env solo se avvii il servizio con ./mvnw spring-boot:run."
