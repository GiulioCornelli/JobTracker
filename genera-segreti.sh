#!/usr/bin/env bash
# Genera le chiavi RSA (RS256) con cui il core firma i JWT. Uso: ./genera-segreti.sh [cartella]
# Default: secrets/jwt (ignorata da git). Non sovrascrive mai chiavi esistenti.
set -euo pipefail
cd "$(dirname "$0")"

DIR="${1:-secrets/jwt}"

if [ -e "$DIR/private.pem" ]; then
  echo "Le chiavi esistono già in $DIR." >&2
  echo "Rigenerarle invalida tutti i token AI e disconnette ogni sessione:" >&2
  echo "se le vuoi davvero nuove, cancellale a mano e rilancia lo script." >&2
  exit 1
fi
command -v openssl >/dev/null || { echo "openssl non trovato: installalo e riprova." >&2; exit 1; }

mkdir -p "$DIR"
# Genero con nomi temporanei: un errore non lascia una coppia a metà che blocca la run successiva
tmp="$(mktemp -d "$DIR/.gen.XXXXXX")"
trap 'rm -rf "$tmp"' EXIT
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:3072 -out "$tmp/private.pem"
openssl rsa -pubout -in "$tmp/private.pem" -out "$tmp/public.pem"

# Leggibili dall'utente (uid diverso) del container tramite bind mount
chmod 644 "$tmp/private.pem" "$tmp/public.pem"
mv "$tmp/public.pem" "$DIR/public.pem"
mv "$tmp/private.pem" "$DIR/private.pem"
chmod 755 "$DIR"

echo "Chiavi create in $DIR (private.pem, public.pem)."
echo "La cartella è ignorata da git: non committarla."
