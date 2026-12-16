# 📌 Job Tracker

> *Titolo provvisorio.* Un'app web per non dimenticarsi dei propri progetti e sapere sempre a
> che punto sono, che anche gli assistenti AI possono leggere e aggiornare, entro limiti decisi
> dall'utente.

## Cos'è

Job Tracker nasce da un problema semplice: tanti progetti aperti, idee annotate in posti
diversi, e la sensazione di perderne qualcuno per strada. L'app raccoglie tutti i progetti, in
corso o ancora solo idee, in un unico posto: si apre e si vede subito cosa è fatto, cosa manca,
cosa è più urgente e cosa è fermo da troppo tempo.

È pensata per una persona, ma progettata per accogliere altri utenti in futuro. La sua
particolarità è che non la aggiorni solo tu: anche un **assistente AI** come Claude Code può
lavorarci. Può spuntare un obiettivo appena completato o annotare un'idea mentre lavorate
insieme. I limiti dell'AI li decidi tu e li fa rispettare l'app, non la buona volontà dell'AI.

## Cosa fa

### Progetti e panoramica

Ogni progetto ha nome, descrizione, **stato** (idea, in corso, in pausa, completato) e
**priorità** (alta, media, bassa). La schermata iniziale è una panoramica di tutti i progetti.
Per ognuno mostra la percentuale di obiettivi completati e la data dell'ultima attività,
cioè l'ultima modifica a progetto, obiettivi, note o documenti, fatta da chiunque. I progetti
non completati e fermi da più di **tre settimane** sono evidenziati, perché non finiscano nel
dimenticatoio.

### Obiettivi

Per ogni progetto c'è una lista di obiettivi da spuntare, con titolo, descrizione e priorità.
Si vedono separati in "da fare" e "fatti", ordinati per priorità.

### Documenti tecnici

Ogni progetto può raccogliere i propri documenti:
- **pagine Markdown** scritte direttamente nell'app;
- **link** a risorse esterne;
- **file caricati** (per esempio PDF), salvati su Garage, uno storage compatibile S3.

I file viaggiano direttamente tra il browser e lo storage tramite URL firmati e a scadenza.
L'app controlla chi può caricare o scaricare, ma i file non passano dal suo server. Quando un
documento o un progetto viene cancellato, anche i suoi file vengono rimossi dallo storage.

### Bacheca note

Ogni progetto ha una bacheca per le idee ancora da concretizzare. Ogni nota porta il nome di
chi l'ha scritta e la data.

### Autori e storico

Ogni contenuto e ogni modifica riportano **chi** li ha fatti: tu oppure una specifica AI.
Ogni AI ha una propria identità e un proprio token di accesso, revocabile in qualsiasi momento.
Ogni progetto ha uno **storico**: chi ha cambiato cosa e quando, com'era prima e com'è dopo.

### Assistenti AI con permessi

Ogni azione che un'AI può compiere ha uno di tre livelli, che puoi cambiare quando vuoi:

| Livello | Cosa succede |
|---|---|
| Consentita | l'app esegue subito l'azione |
| Su approvazione | l'azione non viene eseguita: diventa una **proposta** in attesa |
| Vietata | l'app rifiuta l'azione |

I livelli iniziali:

| Azione dell'AI | Livello |
|---|---|
| Spuntare o togliere la spunta a un obiettivo | consentita |
| Aggiungere una nota in bacheca (firmata) | consentita |
| Modificare obiettivi scritti dall'AI stessa | consentita |
| Modificare descrizione o priorità di un progetto | su approvazione |
| Modificare obiettivi scritti dall'utente | su approvazione |
| Creare o cancellare obiettivi | su approvazione |
| Cancellare progetti | vietata |
| Qualsiasi altra azione | su approvazione |

La lettura è sempre consentita. Per te, l'utente, non ci sono limiti.

### Proposte da approvare

Le azioni "su approvazione" finiscono in una coda. Per ogni proposta vedi chi l'ha fatta, su
cosa, com'era prima e come sarebbe dopo. Quando l'approvi, la modifica viene applicata e finisce
nello storico, con l'AI come autore e te come approvatore. Puoi farlo in qualsiasi momento,
anche quando non sei in chat con l'AI. Se nel frattempo l'elemento è cambiato, la proposta
diventa **superata** e non si può più approvare: l'AI dovrà rifarla sulla versione aggiornata.

## Come funzionerà nella prima versione completa

Oggi l'app si usa dall'**interfaccia web** (Svelte 5 + SvelteKit, su `http://localhost`):
home con i conteggi per stato e i progetti in evidenza, vista di ogni progetto con obiettivi,
scadenze, documenti, bacheca e storico, proposte delle AI da approvare, avvisi, note generali,
permessi e token delle AI, tema scuro o chiaro; all'apertura un popup ricorda gli obiettivi
scaduti o in scadenza entro 3 giorni. La prima versione completa aggiunge:
- **un server MCP** (Python): gli strumenti con cui Claude Code o altri harness leggono e
  modificano i progetti. Il server non tocca mai il database, chiama l'API dell'app con il token
  di quella AI, quindi permessi e proposte valgono anche lì;
- **log centralizzati** (Alloy → Loki → Grafana) per trovare gli errori di tutti i servizi in
  un unico posto.

## Architettura

```
browser / assistente AI
        │
     Traefik ──► frontend (Svelte, su nginx)
        │
        ├──► core ──► PostgreSQL
        │     │
        │     └──► document-service (interno) ──► Garage
        │
        ├──► mcp ──► (chiama l'API del core)
        └──► Garage (solo URL firmati, su un dominio dedicato)
```

| Servizio | Tecnologia | Ruolo |
|---|---|---|
| `core` | Java 25, Spring Boot 4, Spring Modulith | tutto il dominio: unico a scrivere nel database e a decidere cosa può fare un'AI |
| `document-service` | Java 25, Spring Boot 4, AWS SDK S3 | **interno**: prepara gli URL firmati per Garage e cancella i file; lo chiama solo il core |
| `core-db` | PostgreSQL 17 | dati del core |
| `garage` | Garage v2 | file caricati |
| `frontend` | Svelte 5 + SvelteKit (SPA) su nginx | interfaccia web |
| `mcp` | Python, SDK MCP ufficiale | accesso per le AI *(in arrivo)* |
| `traefik` | Traefik v3 | gateway: unico ingresso (`localhost` → frontend, `localhost/api` → core, `s3.localhost` → Garage) |

Principi seguiti nel codice:
- ogni scrittura nel core passa da un unico punto, che applica i permessi dell'AI e scrive lo
  storico nella stessa transazione;
- nessuna chiamata di rete dentro una transazione del database: la cancellazione dei file su
  Garage avviene dopo il salvataggio, come evento salvato nel database e ritentato se fallisce;
- il core verifica da sé ogni token (JWT firmati RS256);
- il core è diviso in moduli con confini verificati dai test (Spring Modulith), che si possono
  estrarre in servizi separati se un giorno servirà.

## Struttura della repo

| Percorso | Contenuto |
|---|---|
| `core/` | il servizio principale (API, permessi, proposte, storico) |
| `document-service/` | servizio interno per i file su Garage |
| `frontend/` | interfaccia web (SvelteKit, servita da nginx; test con vitest e Playwright) |
| `garage/` | configurazione di Garage (`garage.toml`) e script di inizializzazione (`init.sh`) |
| `docker-compose.yml` | tutti i servizi; espone solo Traefik (porta 80) |
| `docker-compose.dev.yml` | aggiunte per lo sviluppo: porte dirette di core, database, Garage, dashboard di Traefik |
| `traefik/` | spiegazione della configurazione del gateway |
| `.env.example` | modello delle variabili d'ambiente da copiare in `.env` |
| `LICENSE` | testo della licenza AGPL-3.0 |

## Installazione

### Requisiti

- Docker con Docker Compose v2
- `openssl` (per generare segreti e chiavi)
- Solo per sviluppare: Java 25 (Maven arriva con il wrapper `./mvnw`)

### Passi (dalla cartella della repo)

1. **Configurazione**
   ```bash
   cp .env.example .env
   ```
   Compila il `.env` seguendo i commenti: segreti di Garage (`openssl rand -hex 32`,
   `openssl rand -base64 32`), password del database, e il tuo utente
   `JOBTRACKER_USER_NAME` / `JOBTRACKER_USER_PASSWORD` (da 12 caratteri a 72 byte).
   Il `.env` è ignorato da git: non committarlo.

2. **Garage** (la prima volta)
   ```bash
   docker compose up -d garage
   ./garage/init.sh
   ```
   Copia nel `.env` `GARAGE_ACCESS_KEY_ID` e `GARAGE_SECRET_ACCESS_KEY` stampate alla fine
   (la secret si vede solo questa volta).

3. **Chiavi JWT del core** (la prima volta; senza, il core non parte)
   ```bash
   mkdir -p secrets/jwt
   openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:3072 -out secrets/jwt/private.pem
   openssl rsa -pubout -in secrets/jwt/private.pem -out secrets/jwt/public.pem
   chmod 644 secrets/jwt/*.pem
   ```
   `secrets/` è ignorata da git. Rigenerando le chiavi, i token delle AI vanno ricreati.

4. **Avvio**
   ```bash
   docker compose up -d --build
   docker compose ps            # traefik, core e document-service: healthy
   ```
   Con `COMPOSE_FILE=docker-compose.yml:docker-compose.dev.yml` nel `.env` (default di
   `.env.example`) partono anche le porte di sviluppo; togliendo quella riga resta aperta solo la
   porta 80 di Traefik, come su un server.

5. **Prova**
   ```bash
   curl -s localhost/api/auth/me -o /dev/null -w '%{http_code}\n'        # 401: il core risponde via Traefik
   curl -s -c jar -X POST localhost/api/auth/login \
     -H 'Content-Type: application/json' -d '{"username":"…","password":"…"}' -w '%{http_code}\n'   # 204
   ```
   Le richieste di modifica dal browser richiedono anche l'header `X-XSRF-TOKEN` con il valore
   del cookie `XSRF-TOKEN`; le AI usano invece `Authorization: Bearer <token>`.

### Indirizzi

| Indirizzo | Cosa | Configurazione |
|---|---|---|
| `http://localhost` | interfaccia web | sempre |
| `http://localhost/api/...` | API del core, passando da Traefik | sempre |
| `http://localhost:5173` | interfaccia web con ricarica a caldo (`npm run dev` in `frontend/`) | sviluppo |
| `http://s3.localhost` | Garage, solo per gli URL firmati | sempre |
| `http://localhost:8080` | core diretto, con Swagger su `/swagger-ui.html` | sviluppo |
| `localhost:5433` | database del core (psql, DBeaver) | sviluppo |
| `http://localhost:3909` | interfaccia web di Garage | sviluppo |
| `http://localhost:8081` | dashboard di Traefik | sviluppo |

I browser e curl risolvono `*.localhost` da soli; il resolver del sistema no (vedi
`traefik/README.md`).

### Sviluppo e test

```bash
(cd core && ./mvnw test)               # serve Docker attivo (Testcontainers avvia PostgreSQL)
(cd document-service && ./mvnw test)
(cd frontend && npm run check && npm run test && npm run build)
# percorso completo nel browser, con lo stack avviato e le credenziali dell'utente:
(cd frontend && E2E_USER=… E2E_PASSWORD=… npm run e2e)
```

## API

### Endpoint del core (pubblici, sotto `/api`)

Errori nel formato standard RFC 9457 (`application/problem+json`). Le modifiche e le
cancellazioni richiedono la `version` letta dal client: se è vecchia la risposta è 409.
Per un'AI ogni scrittura segue il suo livello di permesso: eseguita (2xx), trasformata in
proposta (**202** con `proposalId`) o vietata (**403**).

| Metodo | Percorso | Chi | Cosa fa |
|---|---|---|---|
| `POST` | `/api/auth/login` | tutti | login con `{username, password}`; imposta il cookie di sessione `JT_SESSION` |
| `POST` | `/api/auth/logout` | tutti | cancella il cookie di sessione |
| `GET` | `/api/auth/me` | utente, AI | chi sono (`id`, `name`, `kind`) |
| `GET` | `/api/actors` | utente, AI | elenco di utente e AI, per mostrare gli autori |
| `POST` | `/api/ai-clients` | solo utente | crea un client AI e restituisce il suo token (mostrato una volta sola) |
| `GET` | `/api/ai-clients` | solo utente | elenco dei client AI con scadenza e revoca del token |
| `POST` | `/api/ai-clients/{id}/token` | solo utente | nuovo token, i precedenti vengono revocati |
| `DELETE` | `/api/ai-clients/{id}/token` | solo utente | revoca tutti i token del client |
| `GET` | `/api/projects` | utente, AI | panoramica: stato, priorità, % obiettivi fatti, ultima attività, progetto fermo |
| `POST` | `/api/projects` | utente, AI* | crea un progetto |
| `GET` | `/api/projects/{id}` | utente, AI | dettaglio del progetto |
| `PATCH` | `/api/projects/{id}` | utente, AI* | modifica nome, descrizione, stato, priorità, scadenza (`dueDate`, `""` la toglie) |
| `DELETE` | `/api/projects/{id}?version=` | utente, AI* | cancella il progetto con obiettivi, note, documenti e file |
| `GET` | `/api/projects/{id}/objectives` | utente, AI | obiettivi: prima da fare, poi fatti, per priorità |
| `POST` | `/api/projects/{id}/objectives` | utente, AI* | crea un obiettivo |
| `PATCH` | `/api/projects/{id}/objectives/{oid}` | utente, AI* | modifica titolo, descrizione, priorità, scadenza |
| `PUT` | `/api/projects/{id}/objectives/{oid}/done` | utente, AI* | spunta / toglie la spunta |
| `DELETE` | `/api/projects/{id}/objectives/{oid}?version=` | utente, AI* | cancella l'obiettivo |
| `GET` | `/api/objectives/due?withinDays=3` | utente, AI | obiettivi non fatti scaduti o in scadenza (1–30 giorni) |
| `GET` | `/api/projects/{id}/notes` | utente, AI | bacheca note, più recenti prima |
| `POST` | `/api/projects/{id}/notes` | utente, AI* | aggiunge una nota |
| `PATCH` / `DELETE` | `/api/projects/{id}/notes/{nid}` | utente, AI* | modifica / cancella una nota |
| `GET` / `POST` | `/api/notes` | utente, AI* | bacheca generale, fuori dai progetti |
| `PATCH` / `DELETE` | `/api/notes/{nid}` | utente, AI* | modifica / cancella una nota generale |
| `PUT` | `/api/notes/{nid}/project` | utente, AI* | sposta una nota generale in un progetto |
| `GET` | `/api/projects/{id}/documents` | utente, AI | documenti (Markdown, link, file pronti) |
| `POST` | `/api/projects/{id}/documents` | utente, AI* | crea un documento Markdown o un link |
| `GET` / `PATCH` / `DELETE` | `/api/projects/{id}/documents/{did}` | utente, AI* | legge / modifica / cancella un documento (per un file, lo cancella anche da Garage) |
| `POST` | `/api/projects/{id}/files` | solo utente | prepara un caricamento: restituisce l'URL firmato per mandare il file a Garage |
| `POST` | `/api/projects/{id}/files/{did}/confirm` | solo utente | conferma che il file è arrivato su Garage |
| `GET` | `/api/projects/{id}/files/{did}/download-url` | utente, AI | URL firmato e a scadenza per scaricare il file |
| `GET` | `/api/projects/{id}/history?limit=50` | utente, AI | storico: chi ha fatto cosa e quando |
| `GET` | `/api/permissions` | utente, AI | livello di ogni azione dell'AI |
| `PUT` | `/api/permissions/{action}` | solo utente | cambia il livello di un'azione (`ALLOWED`, `ON_APPROVAL`, `FORBIDDEN`) |
| `GET` | `/api/proposals?status=PENDING` | utente, AI | proposte dell'AI, con "prima" e "dopo" |
| `POST` | `/api/proposals/{id}/approve` | solo utente | approva: la modifica viene applicata e finisce nello storico |
| `POST` | `/api/proposals/{id}/reject` | solo utente | rifiuta la proposta |
| `GET` | `/actuator/health` | tutti | stato del servizio |
| `GET` | `/swagger-ui.html`, `/v3/api-docs` | tutti | documentazione interattiva dell'API (springdoc) |

\* = per l'AI vale il livello di permesso dell'azione.

### Endpoint interni del document-service

Non è esposto: sta solo sulla rete interna `storage` e lo chiama solo il core (porta 9010).

| Metodo | Percorso | Cosa fa | Usato dal core |
|---|---|---|---|
| `POST` | `/api/presign/upload` | URL firmato per caricare un file (chiave, dimensione e tipo firmati) | sì |
| `POST` | `/api/presign/download` | URL firmato per scaricare un file | sì |
| `GET` | `/api/objects/{key}` | informazioni sul file (dimensione, tipo); 404 se non c'è | sì (conferma) |
| `DELETE` | `/api/objects/{key}` | cancella il file da Garage (204) | sì (dopo il commit) |
| `POST` | `/api/multipart/plan`, `/initiate`, `/part-url`, `/complete`, `/abort` | caricamento a pezzi per file grandi | non ancora |
| `GET` | `/actuator/health` | stato del servizio | healthcheck di Docker |

## Sviluppi futuri

- Importare un progetto da un file Markdown.
- Una sezione separata per gli **argomenti da studiare**.
- Autenticazione con **Keycloak + oauth2-proxy**, agganciati a Traefik.
- Deploy su **Kubernetes**.
- Trasformare una nota della bacheca in obiettivo con un clic.
- Permessi diversi per ogni singola AI.
- Notifiche e promemoria.
- Più utenti, condivisione dei progetti, eventuale commercializzazione.

## Licenza

Distribuito con licenza **GNU Affero General Public License v3.0** (AGPL-3.0): vedi il file
[`LICENSE`](LICENSE). In breve: puoi usare, studiare, modificare e ridistribuire il codice; chi
distribuisce versioni modificate, **o le mette a disposizione di altri via rete** (per esempio
come servizio web), deve rendere disponibile il codice sorgente con la stessa licenza.
