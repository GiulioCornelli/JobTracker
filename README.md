<div align="center">

# 📌 Job Tracker

**Tutti i tuoi progetti in un posto solo, aggiornati da te e dai tuoi assistenti AI,
entro i limiti che decidi tu.**

![Java 25](https://img.shields.io/badge/Java-25-orange?logo=openjdk&logoColor=white)
![Spring Boot 4](https://img.shields.io/badge/Spring_Boot-4-6DB33F?logo=springboot&logoColor=white)
![Svelte 5](https://img.shields.io/badge/Svelte-5-FF3E00?logo=svelte&logoColor=white)
![Python](https://img.shields.io/badge/Python-3-3776AB?logo=python&logoColor=white)
![MCP](https://img.shields.io/badge/MCP-Model_Context_Protocol-000000?logo=modelcontextprotocol&logoColor=white)
![AI](https://img.shields.io/badge/AI-assistenti_con_permessi-D97757?logo=claude&logoColor=white)
![PostgreSQL 17](https://img.shields.io/badge/PostgreSQL-17-4169E1?logo=postgresql&logoColor=white)
![Garage v2](https://img.shields.io/badge/Garage-v2-FF9329)
![S3](https://img.shields.io/badge/storage-S3_compatibile-569A31?logo=amazons3&logoColor=white)
![Docker Compose](https://img.shields.io/badge/Docker-Compose-2496ED?logo=docker&logoColor=white)
![Licenza AGPL-3.0](https://img.shields.io/badge/licenza-AGPL--3.0-blue)

*Titolo provvisorio*

[Cosa fa](#-cosa-fa) · [Assistenti AI](#-gli-assistenti-ai-sotto-controllo) ·
[Architettura](#%EF%B8%8F-architettura) · [Installazione](#-installazione) ·
[Collegare un'AI](#-collegare-unai-con-mcp) · [API](docs/API.md)

</div>

---

## 💡 L'idea

Tanti progetti aperti, idee annotate in posti diversi e la sensazione di perderne qualcuno per
strada. Job Tracker raccoglie tutto in un unico posto: lo apri e vedi subito **cosa è fatto,
cosa manca, cosa scade e cosa è fermo da troppo tempo**.

La sua particolarità è che non lo aggiorni solo tu. Un **assistente AI** come Claude Code può
spuntare un obiettivo appena finito o annotare un'idea mentre lavorate insieme. Cosa può fare
l'AI lo decidi tu, e lo fa rispettare l'app, non la buona volontà dell'AI.

## ✨ Cosa fa

| | |
|---|---|
| 🗂️ **Panoramica dei progetti** | Ogni progetto ha stato (idea, in corso, in pausa, completato), priorità e percentuale di obiettivi fatti. Quelli fermi da più di tre settimane vengono evidenziati. |
| ✅ **Obiettivi** | Una lista da spuntare per ogni progetto, con priorità e scadenza, divisa in "da fare" e "fatti". |
| ⏰ **Scadenze e avvisi** | Gli obiettivi scaduti o in scadenza nei prossimi giorni compaiono negli avvisi, così non sfuggono. |
| 📝 **Note** | Una bacheca per ogni progetto e una generale per le idee senza casa, che puoi spostare in un progetto quando prendono forma. |
| 📚 **Documenti** | Pagine Markdown scritte nell'app, link esterni e file caricati, per esempio PDF. |
| 🕓 **Storico** | Per ogni progetto: chi ha cambiato cosa, quando, com'era prima e com'è dopo. |
| 👤 **Autori** | Ogni contenuto porta il nome di chi l'ha scritto: tu oppure una specifica AI. |

## 🤖 Gli assistenti AI, sotto controllo

Ogni AI ha una propria identità e un proprio token di accesso, che puoi revocare in qualsiasi
momento. Per ogni tipo di azione scegli tu il livello:

| Livello | Cosa succede | Esempio |
|---|---|---|
| 🟢 **Consentita** | L'AI la fa da sola | spuntare un obiettivo completato, aggiungere una nota |
| 🟡 **Su approvazione** | L'AI fa una **proposta** e tu vedi "prima" e "dopo" e decidi | creare un obiettivo, cambiare una priorità |
| 🔴 **Vietata** | L'app rifiuta la richiesta | cancellare un progetto |

Tutto quello che fa un'AI finisce nello storico con il suo nome, come le tue modifiche.

Le AI si collegano tramite **MCP**, il protocollo con cui gli assistenti usano strumenti esterni.
Possono anche caricare file, ma solo dopo che hai approvato la richiesta. Non possono cancellare
progetti. Come collegarne una: [Collegare un'AI con MCP](#-collegare-unai-con-mcp).

## 🏗️ Architettura

```mermaid
flowchart TB
    user(["👤 Utente<br/>browser"]):::ext
    ai(["🤖 Assistente AI<br/>Claude Code e altri"]):::ext

    traefik{{" Traefik<br/>unico ingresso"}}:::gw

    subgraph app["⚙️ Applicazione"]
        direction LR
        fe[" frontend<br/>SvelteKit su nginx"]:::svc
        core[" core<br/>Java 25 · Spring Boot 4"]:::svc
        mcp[" mcp<br/>Python"]:::svc
        docs[" document-service<br/>interno · link firmati"]:::svc
    end

    subgraph data[" Dati"]
        direction LR
        pg[(" PostgreSQL 17<br/>dati, permessi, storico")]:::db
        garage[(" Garage v2<br/>file · compatibile S3")]:::db
    end

    subgraph obs[" Log · in arrivo"]
        direction LR
        alloy["Alloy"]:::todo --> loki[("Loki")]:::todo --> grafana["Grafana"]:::todo
    end

    user --> traefik
    ai --> traefik
    traefik -->|"/"| fe
    traefik -->|"/api"| core
    traefik -->|"/mcp"| mcp
    traefik -->|"s3.* · link firmati"| garage
    mcp -->|"API del core<br/>con il token dell'AI"| core
    core --> pg
    core -->|"chiede link,<br/>cancella file"| docs
    docs --> garage
    app -.->|"log dei container"| alloy

    classDef gw fill:#24a1c1,stroke:#1b7a93,color:#fff
    classDef svc fill:#eef4ff,stroke:#5b7bd5,color:#1a2a52
    classDef db fill:#fff4e0,stroke:#d99a2b,color:#5a3b00
    classDef ext fill:#f3f3f3,stroke:#888,color:#222
    classDef todo fill:#f7f7f7,stroke:#999,color:#555,stroke-dasharray:5 5
```

### I servizi in breve

| Servizio | Tecnologia | Cosa fa |
|---|---|---|
| 🚦 **traefik** | Traefik v3 | La porta d'ingresso: riceve ogni richiesta e la manda al servizio giusto. È l'unico raggiungibile da fuori. |
| 🖥️ **frontend** | Svelte 5 + SvelteKit su nginx | L'interfaccia web che usi dal browser. |
| 🧠 **core** | Java 25, Spring Boot 4, Spring Modulith | Il cervello: progetti, obiettivi, note, permessi delle AI, proposte e storico. È l'unico che scrive nel database. |
| 🗄️ **core-db** | PostgreSQL 17 | Dove sono salvati tutti i dati, tranne i file. |
| 📦 **document-service** | Java 25, Spring Boot 4 | Servizio interno: prepara i link sicuri e a scadenza per caricare e scaricare i file, e li cancella quando non servono più. |
| 💾 **garage** | Garage v2 (compatibile S3) | Dove sono salvati i file caricati. I file passano direttamente tra il browser e Garage, senza transitare dal core. |
| 🔌 **mcp** | Python, SDK MCP ufficiale | Il punto d'accesso per gli assistenti AI: traduce le loro richieste in chiamate al core, con il loro token. Non decide nulla da solo. |
| 📊 **Alloy · Loki · Grafana** | — | *In arrivo:* raccolta e consultazione dei log. |

<details>
<summary><b>Principi seguiti nel codice</b></summary>

- Ogni scrittura nel core passa da un unico punto, che applica i permessi dell'AI e scrive lo
  storico nella stessa transazione.
- Nessuna chiamata di rete dentro una transazione del database: la cancellazione dei file su
  Garage avviene dopo il salvataggio, come evento salvato e ritentato se fallisce.
- Il core verifica da sé ogni token (JWT firmati RS256).
- Il core è diviso in moduli con confini verificati dai test (Spring Modulith), estraibili in
  servizi separati se un giorno servirà.

</details>

## 📂 Struttura della repo

| Percorso | Contenuto |
|---|---|
| `core/` | il servizio principale (API, permessi, proposte, storico) |
| `document-service/` | servizio interno per i file su Garage |
| `frontend/` | interfaccia web (SvelteKit su nginx; test con vitest e Playwright) |
| `mcp/` | server MCP per gli assistenti AI (Python; test con pytest) |
| `garage/` | configurazione di Garage (`garage.toml`) e script di inizializzazione (`init.sh`) |
| `traefik/` | configurazione del gateway |
| `docker-compose.yml` | tutti i servizi; espone solo Traefik (porta 80) |
| `docker-compose.dev.yml` | aggiunte per lo sviluppo: porte dirette e strumenti di debug |
| `.env.example` | modello delle variabili d'ambiente da copiare in `.env` |
| `genera-segreti.sh` | crea le chiavi JWT del core in `secrets/jwt` |
| `docs/` | documentazione: [installazione](docs/INSTALLAZIONE.md), [collegamento MCP](docs/MCP.md), [API](docs/API.md), [Traefik](docs/TRAEFIK.md), [Garage](docs/GARAGE.md), [frontend](docs/FRONTEND.md) |
| `LICENSE` | testo della licenza AGPL-3.0 |

## 🚀 Installazione

Serve solo Docker con Docker Compose. In breve:

```bash
git clone https://github.com/GiulioCornelli/JobTracker.git && cd JobTracker
cp .env.example .env          # poi compila le variabili
./genera-segreti.sh           # chiavi JWT del core
docker compose up -d garage && ./garage/init.sh
docker compose up -d --build
```

La guida passo passo (variabili, Garage, controlli, aggiornamenti, backup) è in
**[INSTALLAZIONE.md](docs/INSTALLAZIONE.md)**.

## 🔌 Collegare un'AI con MCP

1. In **Impostazioni** crea un client AI e copia il suo token.
2. Scegli cosa può fare da sola, cosa solo con la tua approvazione e cosa mai.
3. Collega l'assistente all'indirizzo `/mcp` dell'app e verifica che legga i tuoi progetti.

La guida completa, con la sezione dedicata a
<img src="docs/img/claude.svg" alt="" width="16" height="16"> [Claude Code](docs/MCP.md#claude-code),
è in **[MCP.md](docs/MCP.md)**.

## 🛠️ Sviluppo e test

```bash
(cd core && ./mvnw test)               # serve Docker attivo (Testcontainers avvia PostgreSQL)
(cd document-service && ./mvnw test)
(cd mcp && uv run pytest)              # serve uv
(cd frontend && npm run check && npm run test && npm run build)
# percorso completo nel browser, con lo stack avviato e le credenziali dell'utente:
(cd frontend && E2E_USER=… E2E_PASSWORD=… npm run e2e)
```

## 📡 API

L'elenco completo degli endpoint, con chi può usarli e cosa fanno, è in **[API.md](docs/API.md)**.
Con l'app avviata, la documentazione interattiva è su `/swagger-ui.html`.

## 🗺️ Sviluppi futuri

- [ ] Log centralizzati con Alloy, Loki e Grafana
- [ ] Importare un progetto da un file Markdown
- [ ] Una sezione separata per gli **argomenti da studiare**
- [ ] Trasformare una nota in obiettivo con un clic
- [ ] Permessi diversi per ogni singola AI
- [ ] Notifiche e promemoria
- [ ] Autenticazione con **Keycloak + oauth2-proxy**
- [ ] Deploy su **Kubernetes**
- [ ] Più utenti e condivisione dei progetti

## 📄 Licenza

Distribuito con licenza **GNU Affero General Public License v3.0** (AGPL-3.0): vedi
[`LICENSE`](LICENSE). In breve: puoi usare, studiare, modificare e ridistribuire il codice; chi
distribuisce versioni modificate, **o le mette a disposizione di altri via rete** (per esempio
come servizio web), deve rendere disponibile il codice sorgente con la stessa licenza.
