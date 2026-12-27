# 📡 API di Job Tracker

[← Torna al README](README.md)

Tutte le richieste esterne passano da Traefik. Il core risponde sotto `/api`; il document-service
è interno e non si raggiunge da fuori. La documentazione interattiva del core è su
`/swagger-ui.html`.

## Endpoint del core (pubblici, sotto `/api`)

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
| `POST` | `/api/projects/{id}/files` | utente, AI* | chiede di caricare un file (`{fileName, size, contentType}`): **201** con l'URL firmato per mandarlo a Garage; per un'AI con livello `ON_APPROVAL` **202** con `proposalId`, senza documento né URL fino all'approvazione |
| `GET` | `/api/projects/{id}/files/pending` | utente, AI | i propri file non ancora caricati e confermati (`id`, `fileName`, `size`, `contentType`, `createdAt`) |
| `POST` | `/api/projects/{id}/files/{did}/upload-url` | utente, AI | nuovo URL firmato per un proprio file in sospeso (quello di altri: 404; già caricato: 409; AI con `FILE_UPLOAD` vietata: 403) |
| `POST` | `/api/projects/{id}/files/{did}/confirm` | utente, AI | conferma che il file è arrivato su Garage; l'AI solo sui propri file (altrui: 404) e senza una seconda approvazione (con `FILE_UPLOAD` vietata: 403) |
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

## Endpoint interni del document-service

Non è esposto: sta solo sulla rete interna `storage` e lo chiama solo il core (porta 9010).

| Metodo | Percorso | Cosa fa | Usato dal core |
|---|---|---|---|
| `POST` | `/api/presign/upload` | URL firmato per caricare un file (chiave, dimensione e tipo firmati) | sì |
| `POST` | `/api/presign/download` | URL firmato per scaricare un file | sì |
| `GET` | `/api/objects/{key}` | informazioni sul file (dimensione, tipo); 404 se non c'è | sì (conferma) |
| `DELETE` | `/api/objects/{key}` | cancella il file da Garage (204) | sì (dopo il commit) |
| `POST` | `/api/multipart/plan`, `/initiate`, `/part-url`, `/complete`, `/abort` | caricamento a pezzi per file grandi | non ancora |
| `GET` | `/actuator/health` | stato del servizio | healthcheck di Docker |
