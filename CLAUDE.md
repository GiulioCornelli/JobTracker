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

Fasi 1 e 2 del piano (`../docs/superpowers/plans/2026-12-11-job-tracker-piano.md`) fatte
su `main` (smoke test superato). Esistono:
- `document-service/` (package `jobtracker.document`, config `jobtracker.s3`);
- `garage/` (`garage.toml`, `init.sh` che crea layout, bucket e chiave);
- `core/` (package `jobtracker.core`, moduli Modulith `common`, `identity`, `governance`,
  `projects`, `notes`, `documents`, `overview`; migrazioni Flyway V1–V7).

Fase 3 (Traefik) fatta: `docs/TRAEFIK.md` spiega la configurazione. Fase 4 (frontend) fatta
(core: migrazioni V6 scadenze, V7 note generali). Fase 6 (`mcp/`, server MCP) sul ramo `sviluppo`:
piano in `../docs/superpowers/plans/2026-12-27-mcp-piano.md`.
Servizi compose: `traefik` (unico con porte in `docker-compose.yml`: 80), `frontend`,
`mcp`, `garage`, `core-db`, `core`, `document-service` (solo sulla rete interna
`storage`: dall'host si raggiunge con `docker compose exec document-service curl ...`).
`docker-compose.dev.yml` aggiunge le porte di sviluppo (core 8080, database 5433, Garage admin
3903, dashboard Traefik 8081) e il servizio `garage-webui` (porta 3909, solo in sviluppo);
si attiva con `COMPOSE_FILE` nel `.env`.
Rotte Traefik dalle etichette: `Host(APP_HOST)` → frontend, `Host(APP_HOST) && PathPrefix(/api)` → core
(vince la regola più lunga), `Host(APP_HOST) && PathPrefix(/mcp)` → mcp,
`Host(S3_HOST)` → Garage. Regola: rotta principale di ogni servizio nelle **etichette**; middleware
condivisi, limite ai login e rotte di prova nel **file provider** (`traefik/dynamic/`, ricaricato a
caldo; esempi non attivi in `traefik/esempi/`). Il core usa `security-headers@file`. Il core legge gli header `X-Forwarded-*`
(`server.forward-headers-strategy: framework`).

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
Config in `core/src/main/resources/application.yml`; porta 8080. I test usano chiavi JWT
di prova (`core/src/test/resources/jwt/test-only-*.pem`) e gli helper `@IntegrationTest`,
`TestAuth` (login utente, token AI), `MutableClock`. `ModularityTest` verifica i confini
tra moduli: non deve mai diventare rosso.

frontend (`frontend/`, Node LTS, SvelteKit SPA con adapter-static, Svelte 5 rune, TypeScript;
import interni `#lib/...` con estensione; stile in CSS puro con token in `src/app.css`):
```bash
cd frontend
npm run dev                         # 5173, proxy di /api verso http://localhost (serve lo stack avviato)
npm run check && npm run test && npm run build
E2E_USER=… E2E_PASSWORD=… npm run e2e   # Playwright contro http://localhost (desktop e 390×844)
```
Tutte le chiamate al core passano da `src/lib/api/client.ts` (CSRF, 401 → login, 409 →
`ConflictError`, 202 → proposta, mai mostrata come fatta). Il Markdown passa sempre da
`src/lib/markdown.ts` (marked → DOMPurify). La CSP sta in `frontend/nginx/default.conf.template`;
il `Dockerfile` ci scrive gli hash degli script della build.

mcp (`mcp/`, Python 3.15, `uv`, SDK `mcp` **v2**: `MCPServer`, non `FastMCP`):
```bash
cd mcp
uv run ruff check . && uv run ruff format --check . && uv run mypy . && uv run pytest
uv run pytest tests/test_core_api.py -k nome      # singolo test
```
Ogni strumento inoltra al core il token ricevuto (`core_api.py`): nessun controllo, cache o stato qui.
Le descrizioni di strumenti e parametri sono parte del comportamento: se cambia una regola del core
(limiti, ordine, campi, permessi) vanno aggiornate. Un test controlla solo che non manchino.

Infrastruttura (dalla radice, usa `.env` della radice; copia da `.env.example`):
```bash
docker compose up -d garage && ./garage/init.sh   # prima volta: poi copia le chiavi nel .env
./genera-segreti.sh                                # prima volta: chiavi JWT del core in ./secrets/jwt; senza, il core non parte
docker compose up -d --build
```
Il core legge anche `JOBTRACKER_USER_NAME` / `JOBTRACKER_USER_PASSWORD` (utente creato o
aggiornato all'avvio) e `DOCUMENT_SERVICE_URL` (impostata dal compose).

## Architettura (da rispettare)

Traefik (gateway) → frontend (Svelte 5 + SvelteKit SPA su nginx), core (Java 25,
Spring Boot 4, Spring Modulith → PostgreSQL), mcp (Python). Log: Alloy → Loki → Grafana.

- **Solo il core** applica permessi dell'AI, proposte da approvare e storico. L'mcp chiama
  l'API del core con il token dell'AI, mai il database.
- **Il document-service è interno**: nessuna rotta Traefik, lo chiama solo il core. Il core
  controlla i permessi, genera la chiave (UUID) del file, chiede l'URL firmato al
  document-service e lo passa al browser, che scambia il file direttamente con Garage.
  Nessun client riceve URL di cancellazione. Un'AI riceve l'URL di caricamento solo dopo il consenso
  dell'utente (`FILE_UPLOAD`) e conferma solo i propri file (`ActionHandler.alreadyApproved`).
- Garage è esposto da Traefik solo per gli URL firmati, su un **dominio dedicato** (host e
  percorso fanno parte della firma S3: niente prefissi di percorso). Il presigner usa
  `GARAGE_PUBLIC_ENDPOINT`, il client S3 interno `GARAGE_ENDPOINT`.
- Ogni richiesta esterna passa da Traefik; il core verifica da sé il JWT (RS256; utente
  con cookie `JT_SESSION` + CSRF, AI con header `Authorization`).
- Nel core **ogni scrittura passa da `ActionGate`** (`governance`): applica il livello di
  permesso dell'AI (consentita / proposta / vietata), scrive lo storico nella stessa
  transazione e chiude le proposte superate. Un nuovo tipo di modifica = un comando +
  un `ActionHandler`, mai una scrittura diretta da un controller o service.
- `@Transactional` solo nei service; **mai chiamate HTTP dentro una transazione** (la
  cancellazione dei file su Garage è un evento dopo il commit, salvato nel registro di
  Spring Modulith). Le modifiche portano la `version` letta dal client: se è vecchia → 409.
- Le note stanno in PostgreSQL (MongoDB scartato).

## Segreti

`.env` (radice e `document-service/`) e `secrets/` (chiavi JWT) contengono segreti e sono
ignorati da git: modifica solo i `.env.example`. Guida utente all'installazione: `docs/INSTALLAZIONE.md`.

## Documentazione

I documenti stanno in `docs/` (`INSTALLAZIONE`, `MCP`, `ARCHITETTURA`, `API`, `TRAEFIK`, `GARAGE`, `FRONTEND`); nella
radice restano solo `README.md` (italiano), `README.en.md` (inglese, stesso contenuto) e questo file. Se cambia un comportamento, aggiorna il documento.
