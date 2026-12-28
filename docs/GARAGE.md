# Garage

[← Torna al README](../README.md)

Storage S3 a nodo singolo (Garage v2.0.0) usato da `document-service`.

1. Genera i segreti e mettili nel `.env` della radice:
   - `GARAGE_RPC_SECRET`: `openssl rand -hex 32`
   - `GARAGE_ADMIN_TOKEN`: `openssl rand -base64 32`
2. Avvia Garage: `docker compose up -d garage`
3. Inizializza: `./garage/init.sh` (rieseguibile). Crea layout, bucket (`GARAGE_BUCKET`,
   default `documents`) e la chiave `document-service`.
4. Copia `GARAGE_ACCESS_KEY_ID` e `GARAGE_SECRET_ACCESS_KEY` stampati dallo script nel
   `.env` della radice (lo legge Docker Compose); in `document-service/.env` solo se avvii il
   servizio fuori da Docker con `./mvnw spring-boot:run`. La secret è mostrata solo alla creazione.

`rpc_secret` e `admin_token` non sono in `garage.toml`: Garage li legge dalle variabili
d'ambiente `GARAGE_RPC_SECRET` e `GARAGE_ADMIN_TOKEN`.
