<!-- Logo: add docs/img/logo.svg here -->

<h1 align="center">Job Tracker</h1>

<h3 align="center">Sai sempre a che punto sono i tuoi progetti.</h3>
<p align="center">App web da installare sul tuo PC o server con Docker. Open source, AGPL-3.0.</p>

<p align="center">
  <a href="#installazione"><b>Installazione</b></a> · <a href="#cosa-puoi-farci">Cosa puoi farci</a> ·
  <a href="#assistenti-ai">Assistenti AI</a> · <a href="#architettura">Architettura</a> ·
  <a href="#documentazione">Documentazione</a> · <a href="#licenza">Licenza</a>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Job_Tracker-1.0.0-D97757" alt="Job Tracker 1.0.0">
  <img src="https://img.shields.io/badge/Java-25-orange?logo=openjdk&logoColor=white" alt="Java 25">
  <img src="https://img.shields.io/badge/MCP-Model_Context_Protocol-000000?logo=modelcontextprotocol&logoColor=white" alt="MCP, Model Context Protocol">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-AGPL--3.0-blue" alt="Licenza AGPL-3.0"></a>
</p>

<p align="center"><sub><b>Italiano</b> · <a href="README.en.md">English</a></sub></p>

Job Tracker raccoglie in un'app web i tuoi progetti, con obiettivi, scadenze, note e documenti. La apri
e vedi cosa è fatto, cosa manca e cosa è fermo da troppo tempo. Anche un assistente AI come Claude Code
può leggerla e aggiornarla tramite MCP, il protocollo con cui le AI usano strumenti esterni: decidi tu
quali modifiche può fare da solo e quali devi prima approvare.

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

Apri `http://localhost` ed entra con il nome e la password scritti nel `.env`: compare la home, con i
progetti divisi per stato. Appena avviata, l'app può rispondere 404 per qualche secondo.

Con la configurazione iniziale l'app si raggiunge solo dalla macchina su cui gira. Per un server, imposta
anche `GARAGE_BIND_ADDRESS=0.0.0.0` e segui la [guida all'installazione](docs/INSTALLAZIONE.md), che copre
nomi di dominio, controlli, aggiornamenti e backup.

<p align="left">
  <img src="docs/img/homepage.png" width="1000" alt="Home di Job Tracker: conteggio dei progetti per stato, due progetti in primo piano con gli obiettivi fatti e la bacheca generale">
</p>

## Cosa puoi farci

- **Progetti e obiettivi**: stato, priorità, scadenze e percentuale di obiettivi fatti. I progetti
  fermi da più di 21 giorni vengono evidenziati.
- **Avvisi**: obiettivi scaduti o in scadenza entro 3 giorni, proposte delle AI, progetti fermi.
- **Note**: una bacheca per ogni progetto e una generale, da cui puoi spostare una nota in un progetto.
- **Documenti**: pagine Markdown scritte nell'app, link e file caricati, per esempio PDF.
- **Storico**: chi ha cambiato cosa e quando, tu o una specifica AI, con il prima e il dopo.

## Assistenti AI

Ogni AI ha un proprio token, che puoi revocare. Per ogni azione scegli un livello, e a farlo rispettare
è l'app. Con i permessi iniziali:

| Chiedi all'assistente di | Livello | Cosa succede |
|---|---|---|
| spuntare un obiettivo, aggiungere una nota | **Consentita** | la modifica è immediata |
| creare un obiettivo, cambiare la priorità di un progetto, caricare un file | **Su approvazione** | arriva una proposta e decidi tu |
| cancellare un progetto | **Vietata** | non può: il server MCP non ha uno strumento per farlo |

La lettura è sempre permessa.

### Collegare Claude Code

In **Impostazioni**, riquadro **Client AI**, crea un client e copia il suo token. In un terminale lancia
questa riga da sola e incolla il token (mentre lo incolli non si vede):

```bash
printf 'Token: '; read -rs TOKEN; echo
```

Poi, nello stesso terminale:

```bash
claude mcp add --transport http --scope user jobtracker http://localhost/mcp --header "Authorization: Bearer $TOKEN"
unset TOKEN
```

Apri una nuova sessione e chiedi: *"Elenca i miei progetti su Job Tracker"*. Permessi, altri assistenti
e problemi comuni sono nella [guida MCP](docs/MCP.md).

## Architettura

Ogni richiesta esterna passa da Traefik, che la manda al servizio giusto. Solo il core scrive nel
database e applica i permessi delle AI: il server MCP gli inoltra le richieste con il token
dell'assistente. I file viaggiano direttamente tra il browser e Garage, con link firmati a scadenza.

| Servizio | Tecnologia | Compito |
|---|---|---|
| **traefik** | Traefik v3 | unico ingresso |
| **frontend** | Svelte 5, SvelteKit, nginx | interfaccia web |
| **core** | Java 25, Spring Boot 4, Spring Modulith | API, permessi, proposte, storico |
| **document-service** | Java 25, Spring Boot 4 | link firmati per i file, solo interno |
| **mcp** | Python 3.15, SDK MCP | accesso per gli assistenti AI |
| **core-db** | PostgreSQL 17 | tutti i dati tranne i file |
| **garage** | Garage v2, compatibile S3 | file caricati |

Il diagramma e i principi seguiti nel codice sono in [Architettura](docs/ARCHITETTURA.md).

## Limiti

- Solo HTTP: password e token viaggiano in chiaro, quindi usa l'app sul tuo PC o in una rete di cui
  ti fidi.
- Un solo utente per installazione.
- I permessi valgono per tutte le AI collegate, non per ciascuna.
- Il collegamento MCP è stato provato solo con Claude Code.
- L'interfaccia è solo in italiano.

## Documentazione

| Guida | Contenuto |
|---|---|
| [Installazione](docs/INSTALLAZIONE.md) | configurazione, server, aggiornamenti, backup |
| [MCP](docs/MCP.md) | token, permessi, collegamento di un assistente, problemi comuni |
| [Architettura](docs/ARCHITETTURA.md) | diagramma, servizi, principi del codice |
| [API](docs/API.md) | endpoint del core e strumenti MCP |
| [Traefik](docs/TRAEFIK.md) | rotte e configurazione del gateway |
| [Garage](docs/GARAGE.md) | archivio dei file |
| [Frontend](docs/FRONTEND.md) | comandi e struttura dell'interfaccia |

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

## Supporto

Se Job Tracker ti è utile, lascia una stella alla [repo su GitHub](https://github.com/GiulioCornelli/JobTracker).
Per segnalare un problema apri una [issue](https://github.com/GiulioCornelli/JobTracker/issues).

## Licenza

Copyright © 2026 Giulio Cornelli.

[GNU Affero General Public License v3.0](LICENSE). Chi distribuisce una versione modificata, o la
mette a disposizione di altri via rete, deve renderne disponibile il codice sorgente con la stessa
licenza.
