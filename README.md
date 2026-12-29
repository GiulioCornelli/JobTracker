# Job Tracker

![Job Tracker 1.0.0](https://img.shields.io/badge/Job_Tracker-1.0.0-D97757)
![AI assistant](https://img.shields.io/badge/AI-assistant-D97757?logo=claude&logoColor=white)
![Java 25](https://img.shields.io/badge/Java-25-orange?logo=openjdk&logoColor=white)
![MCP](https://img.shields.io/badge/MCP-Model_Context_Protocol-000000?logo=modelcontextprotocol&logoColor=white)

App web personale per seguire i propri progetti, aggiornabile anche da assistenti AI con permessi decisi da te.

Si installa sulla propria macchina con Docker Compose e raccoglie in un posto solo quello che di
solito finisce sparso (il nome è provvisorio):

- **Progetti e obiettivi**: stato, priorità, scadenze e percentuale di obiettivi fatti. I progetti
  fermi da più di 21 giorni vengono evidenziati.
- **Avvisi**: obiettivi scaduti o in scadenza entro 3 giorni, proposte delle AI, progetti fermi.
- **Note e documenti**: una bacheca per progetto e una generale; pagine Markdown, link e file caricati.
- **Storico**: chi ha cambiato cosa e quando, tu o una specifica AI, con il prima e il dopo.

## Cosa può fare un assistente AI

Un assistente come Claude Code si collega tramite MCP, il protocollo con cui le AI usano strumenti
esterni. Ha un proprio token, revocabile, e ogni sua modifica segue il livello che hai scelto per
quell'azione. Il controllo lo fa l'app, non l'assistente. Con i permessi iniziali:

| Chiedi all'assistente di | Livello | Cosa succede |
|---|---|---|
| spuntare un obiettivo, aggiungere una nota | Consentita | la modifica è immediata |
| creare un obiettivo, cambiare la priorità di un progetto, caricare un file | Su approvazione | arriva una proposta con il prima e il dopo, e decidi tu |
| cancellare un progetto | Vietata | non può: il server MCP non ha uno strumento per farlo |

La lettura è sempre permessa.

## Installazione

Servono Docker con Docker Compose v2, `git`, `openssl` e la porta 80 libera.

1. Scarica il codice, crea la configurazione e genera le chiavi con cui l'app firma i token:

   ```bash
   git clone https://github.com/GiulioCornelli/JobTracker.git
   cd JobTracker
   cp .env.example .env
   ./genera-segreti.sh
   ```

2. Compila nel `.env` `GARAGE_RPC_SECRET`, `GARAGE_ADMIN_TOKEN`, `CORE_DB_PASSWORD`,
   `JOBTRACKER_USER_NAME` e `JOBTRACKER_USER_PASSWORD` (almeno 12 caratteri). I commenti nel file
   dicono come generare i segreti.

3. Prepara Garage, l'archivio dei file:

   ```bash
   docker compose up -d garage
   ./garage/init.sh
   ```

   Lo script stampa **Key ID** e **Secret key**: copiali nel `.env` in `GARAGE_ACCESS_KEY_ID` e
   `GARAGE_SECRET_ACCESS_KEY`. La secret si vede solo questa volta.

4. Avvia tutto:

   ```bash
   docker compose up -d --build
   ```

La [guida all'installazione](docs/INSTALLAZIONE.md) copre anche server, controlli, aggiornamenti e
backup.

## Uso

Apri `http://localhost` ed entra con il nome e la password scritti nel `.env`.

Per collegare Claude Code, crea un client in **Impostazioni**, riquadro **Client AI**, e copia il suo
token. In un terminale lancia questa riga da sola e incolla il token (non si vede mentre lo incolli):

```bash
printf 'Token: '; read -rs TOKEN; echo
```

Poi, nello stesso terminale:

```bash
claude mcp add --transport http --scope user jobtracker http://localhost/mcp --header "Authorization: Bearer $TOKEN"
unset TOKEN
```

Apri una nuova sessione e chiedi: *"Elenca i miei progetti su Job Tracker"*. Permessi, altri
assistenti e problemi comuni sono nella [guida MCP](docs/MCP.md).

## Limiti attuali

- Solo HTTP: password e token viaggiano in chiaro, quindi usa l'app sul tuo PC o in una rete di cui
  ti fidi.
- Un solo utente per installazione.
- I permessi valgono per tutte le AI collegate, non per ciascuna.
- Il collegamento MCP è stato provato solo con Claude Code.

## Sviluppi futuri

- HTTPS e accesso con Keycloak e oauth2-proxy
- Log centralizzati con Alloy, Loki e Grafana
- Permessi diversi per ogni AI
- Notifiche e promemoria
- Importazione di un progetto da un file Markdown
- Trasformazione di una nota in obiettivo con un clic
- Sezione separata per gli argomenti da studiare
- Più utenti e condivisione dei progetti
- Deploy su Kubernetes

## Documentazione

| Documento | Contenuto |
|---|---|
| [Installazione](docs/INSTALLAZIONE.md) | configurazione, server, aggiornamenti, backup |
| [MCP](docs/MCP.md) | token, permessi, collegamento di un assistente |
| [Architettura](docs/ARCHITETTURA.md) | diagramma, servizi, principi del codice |
| [API](docs/API.md) | endpoint del core e strumenti MCP |
| [Traefik](docs/TRAEFIK.md) | rotte e configurazione del gateway |
| [Garage](docs/GARAGE.md) | archivio dei file |
| [Frontend](docs/FRONTEND.md) | comandi e struttura dell'interfaccia |

Nella configurazione di sviluppo (il default di `.env.example`) la documentazione interattiva
dell'API è su `http://localhost:8080/swagger-ui.html`.

## Sviluppo

| Cartella | Contenuto | Test |
|---|---|---|
| `core/` | API, permessi, proposte e storico (Java 25, Spring Boot 4) | `./mvnw test`, con Docker attivo |
| `document-service/` | link firmati per i file (Java 25, Spring Boot 4) | `./mvnw test` |
| `mcp/` | server MCP (Python 3.15, `uv`) | `uv run pytest` |
| `frontend/` | interfaccia web (Svelte 5, SvelteKit) | `npm ci`, poi `npm run check && npm run test` |

I comandi si lanciano dalla rispettiva cartella. Il test completo nel browser è descritto nella
[guida all'installazione](docs/INSTALLAZIONE.md#6-controllare-che-funzioni).

## Licenza

[GNU Affero General Public License v3.0](LICENSE). Chi distribuisce una versione modificata, o la
mette a disposizione di altri via rete, deve renderne disponibile il codice sorgente con la stessa
licenza.
