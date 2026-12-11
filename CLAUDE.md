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

Esiste solo `document-service/` (servizio dell'utente portato da un progetto precedente,
"kubo", da riadattare: è il primo passo del piano, vedi sezione 9 della specifica).
Core, frontend, mcp e gateway non esistono ancora. Il `docker-compose.yml` avvia per ora
Garage, la sua web UI e PostgreSQL, ma usa `./garage/garage.toml` che **non esiste ancora**.

## Comandi

document-service (Maven wrapper, Java 25, Spring Boot 4; legge `.env` dalla propria cartella):
```bash
cd document-service
./mvnw compile
./mvnw test
./mvnw test -Dtest=NomeClasseTest#nomeMetodo   # singolo test
./mvnw spring-boot:run                          # porta 9010
```

Infrastruttura (dalla radice, usa `.env` della radice; copia da `.env.example`):
```bash
docker compose up -d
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
