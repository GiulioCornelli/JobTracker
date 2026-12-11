# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Contesto

Job Tracker (titolo provvisorio): app web per tracciare i propri progetti, accessibile anche
da assistenti AI via MCP con permessi configurabili. Requisiti e architettura sono **fuori
dalla repo**, nella cartella superiore:
- `../docs/superpowers/specs/2026-12-11-gestione-progetti-design.md` — specifica e architettura (fonte di verità)
- `../docs/doc.md` — panoramica
- `../permessi.md` — permessi iniziali dell'AI

L'utente scrive in italiano: rispondi in italiano. Il sistema si progetta passo passo con
l'utente: non introdurre servizi, dipendenze o scelte di stack non concordate.

## Stato

Fase 1 del piano (`../docs/superpowers/plans/2026-12-11-job-tracker-piano.md`): esistono
`document-service/` (package `jobtracker.document`, config `jobtracker.s3`) e `garage/`
(`garage.toml`, `init.sh` che crea layout, bucket e chiave). Core, frontend, mcp e gateway
non esistono ancora. Servizi compose: `garage`, `garage-webui`, `core-db` (PostgreSQL del
futuro core), `document-service` (solo sulla rete interna `storage`, nessuna porta
pubblicata: dall'host si raggiunge con `docker compose exec document-service curl ...`).

## Comandi

document-service (Maven wrapper, Java 25, Spring Boot 4; legge `.env` dalla propria cartella):
```bash
cd document-service
./mvnw compile
./mvnw test
./mvnw test -Dtest=NomeClasseTest#nomeMetodo   # singolo test
./mvnw spring-boot:run                          # porta 9010
```

I test usano il profilo `test` (`src/test/resources/application-test.yml`), non il `.env`.

core (stesso stack; i test usano Testcontainers con `postgres:17`, quindi serve Docker attivo):
```bash
cd core
./mvnw test
./mvnw test -Dtest=NomeClasseTest#nomeMetodo
```
Config in `core/src/main/resources/application.yml` (variabili `CORE_DB_URL`, `CORE_DB_USER`,
`CORE_DB_PASSWORD`); porta 8080. Moduli Modulith = sottopackage di `jobtracker.core`.

Infrastruttura (dalla radice, usa `.env` della radice; copia da `.env.example`):
```bash
docker compose up -d garage && ./garage/init.sh   # prima volta: poi copia le chiavi nel .env
docker compose up -d --build
```

## Architettura (da rispettare)

Traefik (gateway) → frontend (Svelte 5 + SvelteKit SPA su nginx), core (Java 25,
Spring Boot 4, Spring Modulith → PostgreSQL), mcp (Python). Log: Alloy → Loki → Grafana.

- **Solo il core** applica permessi dell'AI, proposte da approvare e storico. L'mcp chiama
  l'API del core con il token dell'AI, mai il database.
- **Il document-service è interno**: nessuna rotta Traefik, lo chiama solo il core. Il core
  controlla i permessi, genera la chiave (UUID) del file, chiede l'URL firmato al
  document-service e lo passa al browser, che scambia il file direttamente con Garage.
  Nessun client riceve URL di cancellazione.
- Garage è esposto da Traefik solo per gli URL firmati, su un **dominio dedicato** (host e
  percorso fanno parte della firma S3: niente prefissi di percorso). Il presigner usa
  `GARAGE_PUBLIC_ENDPOINT`, il client S3 interno `GARAGE_ENDPOINT`.
- Ogni richiesta esterna passa da Traefik; il core verifica da sé il JWT.
- Le note stanno in PostgreSQL (MongoDB scartato).

## Segreti

`.env` (radice e `document-service/`) contiene segreti ed è ignorato da git: modifica solo
i `.env.example`.
