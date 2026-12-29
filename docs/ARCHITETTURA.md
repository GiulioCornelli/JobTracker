# Architettura

[← Torna al README](../README.md)

Tutti i servizi girano con Docker Compose e ogni richiesta esterna passa da Traefik.

```mermaid
flowchart TB
    user(["Utente<br/>browser"]):::ext
    ai(["Assistente AI<br/>Claude Code e altri"]):::ext

    traefik{{"Traefik<br/>unico ingresso"}}:::gw

    subgraph app["Applicazione"]
        direction LR
        fe["frontend<br/>SvelteKit su nginx"]:::svc
        core["core<br/>Java 25 · Spring Boot 4"]:::svc
        mcp["mcp<br/>Python"]:::svc
        docs["document-service<br/>interno · link firmati"]:::svc
    end

    subgraph data["Dati"]
        direction LR
        pg[("PostgreSQL 17<br/>dati, permessi, storico")]:::db
        garage[("Garage v2<br/>file · compatibile S3")]:::db
    end

    subgraph obs["Log · in arrivo"]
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

## Servizi

| Servizio | Tecnologia | Cosa fa |
|---|---|---|
| **traefik** | Traefik v3 | La porta d'ingresso: riceve ogni richiesta e la manda al servizio giusto. È l'unico raggiungibile da fuori. |
| **frontend** | Svelte 5 + SvelteKit su nginx | L'interfaccia web che usi dal browser. |
| **core** | Java 25, Spring Boot 4, Spring Modulith | Il cervello: progetti, obiettivi, note, permessi delle AI, proposte e storico. È l'unico che scrive nel database. |
| **core-db** | PostgreSQL 17 | Dove sono salvati tutti i dati, tranne i file. |
| **document-service** | Java 25, Spring Boot 4 | Servizio interno: prepara i link sicuri e a scadenza per caricare e scaricare i file, e li cancella quando non servono più. |
| **garage** | Garage v2 (compatibile S3) | Dove sono salvati i file caricati. I file passano direttamente tra il browser e Garage, senza transitare dal core. |
| **mcp** | Python, SDK MCP ufficiale | Il punto d'accesso per gli assistenti AI: traduce le loro richieste in chiamate al core, con il loro token. Non decide nulla da solo. |
| **Alloy · Loki · Grafana** | — | *In arrivo:* raccolta e consultazione dei log. |

## Principi seguiti nel codice

- Ogni scrittura nel core passa da un unico punto, che applica i permessi dell'AI e scrive lo
  storico nella stessa transazione.
- Nessuna chiamata di rete dentro una transazione del database: la cancellazione dei file su
  Garage avviene dopo il salvataggio, come evento salvato e ritentato se fallisce.
- Il core verifica da sé ogni token (JWT firmati RS256).
- Il core è diviso in moduli con confini verificati dai test (Spring Modulith), estraibili in
  servizi separati se un giorno servirà.
