# Installazione

Guida passo passo per installare Job Tracker su una macchina con Docker: il tuo PC per provarlo
o svilupparlo, oppure un server. Tutti i comandi si lanciano **dalla cartella della repo**.

## Requisiti

- Docker con Docker Compose v2 (`docker compose version`)
- `git` e `openssl`
- La porta 80 libera sulla macchina (è l'unico ingresso dell'app)
- Solo per sviluppare: Java 25 (Maven arriva con il wrapper `./mvnw`) e Node LTS

## 1. Scaricare il codice

```bash
git clone <indirizzo-della-repo> job-tracker
cd job-tracker
```

## 2. Creare il file di configurazione

```bash
cp .env.example .env
```

Il `.env` contiene i segreti ed è ignorato da git: **non committarlo**. Aprilo e compila i valori
seguendo i commenti:

| Variabile | Cosa metterci |
|---|---|
| `GARAGE_RPC_SECRET` | `openssl rand -hex 32` |
| `GARAGE_ADMIN_TOKEN` | `openssl rand -base64 32` |
| `CORE_DB_PASSWORD` | una password, per esempio `openssl rand -hex 16` |
| `JOBTRACKER_USER_NAME` | il nome del tuo utente nell'app |
| `JOBTRACKER_USER_PASSWORD` | la sua password: da 12 caratteri a 72 byte, altrimenti il core non parte |

`GARAGE_ACCESS_KEY_ID` e `GARAGE_SECRET_ACCESS_KEY` restano vuote: arrivano al passo 4.

**Su un server**, inoltre:
- togli la riga `COMPOSE_FILE=...` (aggiunge le porte di sviluppo) e metti `TRAEFIK_DASHBOARD=false`;
- imposta i nomi con cui il browser raggiunge la macchina: `APP_HOST` (l'app), `S3_HOST` (Garage,
  un nome diverso dal primo), `GARAGE_PUBLIC_ENDPOINT` (`http://` + `S3_HOST`) e
  `CORS_ALLOWED_ORIGINS` (`http://` + `APP_HOST`).

## 3. Generare le chiavi JWT

Il core firma le sessioni e i token delle AI con una coppia di chiavi RSA. Senza, non parte.

```bash
./genera-segreti.sh
```

Lo script crea `secrets/jwt/private.pem` e `secrets/jwt/public.pem` (cartella ignorata da git).
Se le chiavi esistono già si ferma senza toccarle: rigenerarle chiude tutte le sessioni e
invalida tutti i token delle AI, che vanno ricreati.

## 4. Preparare Garage (solo la prima volta)

Garage conserva i file allegati ai progetti. Va avviato e inizializzato una volta:

```bash
docker compose up -d garage
./garage/init.sh
```

Lo script crea il layout, il bucket e la chiave del document-service. Alla fine stampa
**Key ID** e **Secret key**: copiali nel `.env` in `GARAGE_ACCESS_KEY_ID` e
`GARAGE_SECRET_ACCESS_KEY`. La secret si vede solo questa volta.

## 5. Avviare tutto

```bash
docker compose up -d --build
docker compose ps        # traefik, core e document-service: healthy
```

La prima volta la build richiede qualche minuto. Per qualche secondo, finché i servizi non sono
pronti, Traefik può rispondere 404.

## 6. Controllare che funzioni

```bash
curl -s localhost/ -o /dev/null -w '%{http_code}\n'               # 200: l'interfaccia web
curl -s localhost/api/auth/me -o /dev/null -w '%{http_code}\n'    # 401: il core risponde via Traefik
```

Poi apri `http://localhost` (su un server: `http://<APP_HOST>`) ed entra con
`JOBTRACKER_USER_NAME` e `JOBTRACKER_USER_PASSWORD`.

Prova completa nel browser (crea un progetto di prova, carica un file e poi pulisce):

```bash
cd frontend && npm ci && npx playwright install chromium
E2E_USER=… E2E_PASSWORD=… npm run e2e      # su un server: E2E_BASE_URL=http://<APP_HOST>
```

## Collegare un assistente AI

1. Nell'app apri **Impostazioni**, crea un client AI (un nome per ogni assistente) e copia il
   token: si vede una volta sola.
2. Collega l'assistente. Con Claude Code:

   ```bash
   claude mcp add --transport http jobtracker http://localhost/mcp --header "Authorization: Bearer <token>"
   ```

   Su un server usa `http://<APP_HOST>/mcp`. Per usarlo in tutte le cartelle, e non solo in quella
   attuale, aggiungi `--scope user`.
3. Prova chiedendo all'assistente: "elenca i miei progetti su Job Tracker".

Cosa può fare si decide in **Impostazioni**, azione per azione. Le richieste da approvare compaiono
tra le proposte. Per caricare un file l'AI chiede prima il permesso: approvi vedendo nome, tipo e
dimensione, non il contenuto.

Il token vale come una password: non metterlo in file condivisi o in git. Senza HTTPS viaggia in
chiaro nella rete. Se lo perdi, revocalo da **Impostazioni**: smette di funzionare subito.

## Indirizzi

| Indirizzo | Cosa | Configurazione |
|---|---|---|
| `http://localhost` | interfaccia web | sempre |
| `http://localhost/api/...` | API del core, passando da Traefik | sempre |
| `http://localhost/mcp` | server MCP per gli assistenti AI | sempre |
| `http://s3.localhost` | Garage, solo per gli URL firmati | sempre |
| `http://localhost:5173` | interfaccia web con ricarica a caldo (`npm run dev` in `frontend/`) | sviluppo |
| `http://localhost:8080` | core diretto, con Swagger su `/swagger-ui.html` | sviluppo |
| `localhost:5433` | database del core (psql, DBeaver) | sviluppo |
| `http://localhost:3909` | interfaccia web di Garage | sviluppo |
| `http://localhost:8081` | dashboard di Traefik | sviluppo |

"Sviluppo" vuol dire con `COMPOSE_FILE=docker-compose.yml:docker-compose.dev.yml` nel `.env`
(il default di `.env.example`); senza quella riga resta aperta solo la porta 80 di Traefik.
I browser e curl risolvono `*.localhost` da soli; il resolver del sistema no (vedi
`traefik/README.md`).

## Aggiornare

```bash
git pull
docker compose up -d --build
```

All'avvio il core aggiorna da solo il database (migrazioni Flyway): **fai prima un backup**,
per esempio:

```bash
docker compose exec -T core-db pg_dump -U <CORE_DB_USER> <CORE_DB_NAME> > backup-$(date +%F).sql
```

## Fermare

```bash
docker compose down        # i dati restano nei volumi
```

Non usare `docker compose down -v`: cancella i volumi, cioè database e file.
