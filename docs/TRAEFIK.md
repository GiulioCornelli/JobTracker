# Traefik — il gateway

[← Torna al README](../README.md)

Traefik è l'unico ingresso dell'app: riceve tutte le richieste dall'esterno sulla porta 80 e le
smista ai servizi giusti. Non ha un file di configurazione delle rotte: le legge dalle
**etichette** (`labels`) dei container, tramite il socket di Docker.

```
browser ──► :80 Traefik ──┬─ Host localhost + /api ──► core:8080
                          └─ Host s3.localhost ──────► garage:3900
                (rete "jobtracker-default")
document-service sta solo sulla rete "storage": Traefik non lo vede
```

Tutta la configurazione è in `docker-compose.yml`; le variabili sono nel `.env` (modello in
`.env.example`, sezione "Gateway (Traefik)").

## Il servizio `traefik`

```yaml
  traefik:
    image: traefik:${TRAEFIK_VERSION}
    container_name: jobtracker-traefik
    command:
      - --providers.docker=true
      - --providers.docker.exposedByDefault=false
      - --providers.docker.network=jobtracker-default
      - --entryPoints.web.address=:80
      - --entryPoints.web.transport.respondingTimeouts.readTimeout=1h
      - --ping=true
      - --api.insecure=${TRAEFIK_DASHBOARD:-false}
      - --providers.file.directory=/etc/traefik/dynamic
      - --providers.file.watch=true
    volumes:
      - /var/run/docker.sock:/var/run/docker.sock:ro
      - ./traefik/dynamic:/etc/traefik/dynamic:ro
    ports:
      - "${GARAGE_BIND_ADDRESS}:${TRAEFIK_HTTP_PORT}:80"
    healthcheck:
      test: ["CMD", "traefik", "healthcheck", "--ping"]
```

| Riga | Cosa fa | Perché |
|---|---|---|
| `image: traefik:${TRAEFIK_VERSION}` | immagine ufficiale, versione dal `.env` | versione fissata (es. `v3.8.2`), mai `latest`: un aggiornamento non deve arrivare per sorpresa |
| `--providers.docker=true` | Traefik legge i container Docker e le loro etichette | le rotte stanno accanto al servizio che le usa |
| `--providers.docker.exposedByDefault=false` | nessun container è raggiungibile se non ha `traefik.enable=true` | protezione principale: dimenticare un'etichetta non espone niente |
| `--providers.docker.network=jobtracker-default` | Traefik raggiunge i servizi sempre su questa rete | `core` e `garage` sono su due reti: senza questa riga potrebbe usare l'IP della rete `storage`, dove Traefik non c'è (502 a caso) |
| `--entryPoints.web.address=:80` | crea l'ingresso `web` sulla porta 80 del container | le rotte dicono su quale ingresso valgono (`entrypoints=web`) |
| `--entryPoints.web.transport.respondingTimeouts.readTimeout=1h` | quanto aspettare mentre il client invia la richiesta | il default di Traefik v3 è 60 s: un caricamento grande verso Garage verrebbe troncato |
| `--ping=true` | endpoint "sono vivo" | lo usa il `healthcheck` |
| `--api.insecure=${TRAEFIK_DASHBOARD:-false}` | accende la dashboard se `TRAEFIK_DASHBOARD=true` (`:-false` = se manca, spenta) | la dashboard mostra rotte e servizi; la sua porta si apre solo nella configurazione di sviluppo |
| `--providers.file.directory=/etc/traefik/dynamic` | secondo provider: legge la configurazione anche dai file YAML di quella cartella | per le cose trasversali (vedi "Etichette o file provider") |
| `--providers.file.watch=true` | ricarica i file appena cambiano, senza riavviare niente | attivare o spegnere una regola = salvare o spostare un file |
| `./traefik/dynamic:/etc/traefik/dynamic:ro` | monta la **cartella** (non un singolo file) | gli editor salvano creando un file nuovo: un singolo file montato smetterebbe di essere osservato |
| `/var/run/docker.sock:...:ro` | Traefik vede i container | in sola lettura, ma resta un accesso potente: solo Traefik lo riceve |
| `ports: "${GARAGE_BIND_ADDRESS}:${TRAEFIK_HTTP_PORT}:80"` | pubblica la porta 80 sull'host | con `127.0.0.1` è raggiungibile solo dalla tua macchina |
| `healthcheck: traefik healthcheck --ping` | Docker controlla che Traefik risponda | `docker compose ps` mostra `healthy` |
| nessun `networks:` | Traefik sta solo sulla rete `default` | non è sulla rete `storage`: il document-service resta irraggiungibile |

Perché la dashboard si accende con una variabile e non con un flag aggiunto nel compose di
sviluppo: Traefik non mescola flag e variabili d'ambiente nella sua configurazione statica, e in
Docker Compose un `command:` in un secondo file **sostituisce** quello del primo invece di
sommarsi.

## Le etichette sui servizi

### `core`: l'API

```yaml
    labels:
      - traefik.enable=true
      - traefik.http.routers.core.rule=Host(`${APP_HOST}`) && PathPrefix(`/api`)
      - traefik.http.routers.core.entrypoints=web
      - traefik.http.services.core.loadbalancer.server.port=8080
      - traefik.http.routers.core.middlewares=security-headers@file
```

| Etichetta | Cosa fa |
|---|---|
| `traefik.enable=true` | rende il container raggiungibile (vedi `exposedByDefault=false`) |
| `routers.core.rule=Host(...) && PathPrefix(/api)` | le richieste per `localhost` con percorso che inizia per `/api` vanno al core; il resto (es. `/swagger-ui.html`) non viene inoltrato. Le backtick `` ` `` sono la sintassi delle regole di Traefik |
| `routers.core.entrypoints=web` | la rotta vale sull'ingresso `web` (porta 80) |
| `services.core.loadbalancer.server.port=8080` | la porta su cui il core ascolta **dentro** il container |
| `routers.core.middlewares=security-headers@file` | applica alle risposte dell'API il middleware `security-headers`, definito nel file provider (`@file`) |

Il core si fida degli header `X-Forwarded-*` che Traefik aggiunge
(`server.forward-headers-strategy: framework` in `application.yml`): così, quando ci sarà HTTPS,
saprà che il browser è su HTTPS e marcherà `Secure` il cookie CSRF.

### `garage`: lo storage, solo per gli URL firmati

```yaml
    labels:
      - traefik.enable=true
      - traefik.http.routers.garage.rule=Host(`${S3_HOST}`)
      - traefik.http.routers.garage.entrypoints=web
      - traefik.http.services.garage.loadbalancer.server.port=3900
```

La regola è **solo sull'host**: tutto quello che arriva per `s3.localhost` va a Garage così com'è,
senza riscrivere host né percorso. Host e percorso fanno parte della firma degli URL S3: se
cambiassero, Garage risponderebbe 403. Per questo Garage ha un host dedicato e non un percorso
tipo `/s3` (spiegazione completa in `url-firmati-s3-e-gateway.md`, fuori dalla repo).

`GARAGE_PUBLIC_ENDPOINT` (l'host con cui il document-service firma gli URL) deve avere lo stesso
host di `S3_HOST`.

### `document-service`: nessuna etichetta

È voluto: lo chiama solo il core, sulla rete interna `storage`.

## La rete con nome fisso

```yaml
networks:
  default:
    name: jobtracker-default
  storage:
    internal: true
```

Il nome automatico della rete dipende dalla cartella del progetto (es. `job-tracker_default`);
fissandolo, il flag `--providers.docker.network` resta valido ovunque si cloni la repo.

## Due configurazioni: "solo Traefik" e sviluppo

`docker-compose.yml` pubblica **solo** la porta 80 di Traefik: è la configurazione da server.
`docker-compose.dev.yml` aggiunge le porte dirette per lo sviluppo (core 8080, database 5433,
Garage admin 3903, web UI di Garage 3909, dashboard di Traefik 8081 → 8080 nel container).
In Docker Compose le liste `ports:` dei due file si **sommano**: per questo il file base non ha
porte (un secondo file può aggiungerle, non toglierle).

Si sceglie con il `.env`:
- `COMPOSE_FILE=docker-compose.yml:docker-compose.dev.yml` e `TRAEFIK_DASHBOARD=true` → sviluppo;
- senza la riga `COMPOSE_FILE` e con `TRAEFIK_DASHBOARD=false` → solo Traefik.

## Etichette o file provider: cosa va dove

Traefik unisce la configurazione di **due provider**; ogni elemento porta il suffisso della sua
origine (`core@docker`, `security-headers@file`) e da uno si può usare un elemento dell'altro.

| Dove | Cosa ci mettiamo | Perché |
|---|---|---|
| **Etichette** nel compose (`@docker`) | il router principale di ogni servizio (`core`, `garage`, poi frontend e mcp) | il servizio si porta dietro la sua rotta: aggiungi il container, arriva anche la rotta |
| **File provider** in `traefik/dynamic/` (`@file`) | cose trasversali e cose da accendere e spegnere: middleware condivisi, limite ai login, rotte di prova o temporanee | si definiscono una volta e si riusano; cambiano salvando un file, senza ricreare container |

Regola: **una rotta sta in un posto solo**. Se non sai da dove arriva una regola, la dashboard lo
dice dal suffisso.

### I file

| File | Caricato? | Contenuto |
|---|---|---|
| `traefik/dynamic/middlewares.yml` | **sì** (cartella osservata) | `security-headers` (usato dal core) e `limite-login` (definito, non usato in sviluppo) |
| `traefik/esempi/limite-login.yml` | no | router `login-limitato`: limite ai tentativi di login, da attivare con il deploy |
| `traefik/esempi/rotta-di-prova.yml` | no | rotta di prova verso un container `whoami`, per esercitarsi |

**Attivare** un esempio = copiarlo in `traefik/dynamic/`; **spegnerlo** = toglierlo da lì.
Traefik se ne accorge in un paio di secondi (log: `docker compose logs traefik`).

### `security-headers`

```yaml
security-headers:
  headers:
    contentTypeNosniff: true     # X-Content-Type-Options: nosniff — il browser non "indovina" il tipo
    frameDeny: true              # X-Frame-Options: DENY — l'app non può essere inclusa in un iframe altrui
    referrerPolicy: same-origin  # Referrer-Policy — gli indirizzi interni non finiscono ad altri siti
```

Applicato solo al core. **Non** a Garage: le risposte S3 restano intatte. Con HTTPS si aggiungerà
`stsSeconds` (HSTS).

### Limite ai tentativi di login

`limite-login` è un `rateLimit`: in media 5 richieste al minuto per indirizzo IP, con picco di 10.
Oltre, Traefik risponde **429 Too Many Requests** senza disturbare il core. Il router
`login-limitato` (in `esempi/`) lo applica solo a `/api/auth/login`:

```yaml
login-limitato:
  rule: "Path(`/api/auth/login`)"
  entryPoints: [web]
  priority: 100                  # vince su core@docker (priorità di default = lunghezza della regola)
  service: core@docker           # stesso servizio definito con le etichette
  middlewares: [limite-login@file, security-headers@file]
```

Provato: con il file attivo, 15 login sbagliati di fila danno 10 × 401 e poi 429; tolto il file,
la regola sparisce. In sviluppo resta spento (scelta dell'utente); va attivato con il deploy:

```bash
cp traefik/esempi/limite-login.yml traefik/dynamic/
```

### Esercizio: una rotta di prova

```bash
docker run -d --rm --name prova --network jobtracker-default traefik/whoami
cp traefik/esempi/rotta-di-prova.yml traefik/dynamic/
curl prova.localhost            # risponde whoami, con gli header X-Forwarded-* aggiunti da Traefik
rm traefik/dynamic/rotta-di-prova.yml && docker stop prova
```

Nella dashboard compaiono e spariscono `prova@file` (router e servizio).

### Attenzione

- Se `traefik/dynamic/middlewares.yml` manca o ha un errore, il router `core` va in errore
  (usa `security-headers@file`): `localhost/api` risponde 404 e la dashboard mostra il motivo.
- Nel file provider **non** si usano le variabili del `.env`: per questo `login-limitato` filtra
  solo sul percorso, senza `Host(...)` (`/api/auth/login` esiste solo sul core).
- Dal file provider non si raggiunge il `document-service`: Traefik non è sulla rete `storage`.

## La dashboard

`http://localhost:8081/dashboard/` — solo nella configurazione di sviluppo
(`TRAEFIK_DASHBOARD=true` e `docker-compose.dev.yml`), solo da `127.0.0.1`, senza login.
È **in sola lettura**: mostra come Traefik ha capito la configurazione; si modifica con le
etichette o con i file di `traefik/dynamic/`.

| Sezione | Cosa guardare |
|---|---|
| Dashboard (home) | entrypoint `web` (80) e `traefik` (8080 interna); totali di router, servizi, middleware con avvisi ed errori |
| HTTP → Routers | `core@docker`, `garage@docker` e le rotte `@file`: regola, entrypoint, servizio, middleware, eventuale errore |
| HTTP → Services | dove va il traffico (IP sulla rete `jobtracker-default`) e stato **UP** |
| HTTP → Middlewares | `security-headers@file`, `limite-login@file` |

Stessi dati da terminale: `curl -s localhost:8081/api/http/routers` (anche `/api/overview`,
`/api/http/services`, `/api/http/middlewares`, `/api/version`).

## Comandi utili

```bash
docker compose ps traefik                          # deve essere healthy
docker compose logs traefik                        # errori di configurazione delle rotte
curl -s -o /dev/null -w '%{http_code}\n' localhost/api/auth/me   # 401: il core risponde passando da Traefik
```

## Da sapere

- Traefik instrada un container solo quando il suo healthcheck è `healthy`: subito dopo un avvio
  `localhost/api/...` risponde **404 per qualche secondo** (il core impiega circa 8–10 s), poi
  funziona. Non è un errore di configurazione.
- `*.localhost` lo risolvono da soli i browser e curl, **non** il resolver del sistema: un programma
  Java o Python che deve parlare con `s3.localhost` va puntato a `127.0.0.1` con l'header
  `Host: s3.localhost`, oppure serve una riga in `/etc/hosts`.
- Per ora solo HTTP. HTTPS (certificati con Let's Encrypt) arriva con il deploy su un server,
  insieme all'attivazione del limite ai tentativi di login (già pronto in `esempi/`).
