# 📡 API di Job Tracker

[← Torna al README](../README.md)

Tutte le richieste esterne passano da Traefik. Il core risponde sotto `/api`, il server
MCP su `/mcp`; il document-service è interno e non si raggiunge da fuori. La documentazione
interattiva del core è su `/swagger-ui.html`.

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

## Endpoint del server MCP (per gli assistenti AI)

Il server MCP non è un'API REST: ha un solo endpoint, e le operazioni sono **strumenti** (`tools`)
chiamati con messaggi JSON-RPC. Lo fa l'assistente da solo; come collegarlo è in [MCP.md](MCP.md).

| Metodo | Percorso | Chi | Cosa fa |
|---|---|---|---|
| `POST` | `/mcp` | AI, con `Authorization: Bearer <token>` | riceve i messaggi MCP (Streamable HTTP, senza sessione): `initialize`, `tools/list`, `tools/call` |
| `GET` | `/health` | solo interno, porta 8000 | stato del servizio, per l'healthcheck di Docker |

Il token viene inoltrato al core, che lo controlla quando uno strumento legge o scrive dati.

### Strumenti di lettura

Sempre permessi. `?` = parametro facoltativo.

| Strumento | Parametri | Cosa fa |
|---|---|---|
| `list_projects` | nessuno | panoramica di tutti i progetti |
| `get_project` | `project_id` | un progetto con obiettivi ed elenco dei documenti |
| `list_notes` | `project_id?` | note di un progetto; senza `project_id`, della bacheca generale |
| `get_document` | `project_id`, `document_id` | un documento completo; per un file, il link per scaricarlo |
| `list_due_objectives` | `within_days?` | obiettivi scaduti o in scadenza, in tutti i progetti |
| `get_history` | `project_id`, `limit?` | storico: chi ha cambiato cosa e quando |
| `list_proposals` | `status?` | proposte delle AI nello stato richiesto (se omesso, quelle in attesa) |
| `list_permissions` | nessuno | livello di permesso di ogni azione |
| `list_pending_uploads` | `project_id` | i propri file approvati ma non ancora caricati e confermati |
| `get_upload_url` | `project_id`, `document_id` | nuovo link per caricare un proprio file in sospeso |

### Strumenti di scrittura

Ognuno segue il livello di permesso della sua azione. La risposta contiene `esito`: `eseguita`, con
l'elemento aggiornato, oppure `proposta`, con `proposalId` (la modifica **non** è ancora avvenuta).
Se l'azione è vietata, lo strumento risponde con un errore.

| Strumento | Parametri | Permesso | Cosa fa |
|---|---|---|---|
| `create_project` | `name`, `status`, `priority`, `description?`, `due_date?` | `PROJECT_CREATE` | crea un progetto |
| `update_project` | `project_id`, `version`, `name?`, `description?`, `status?`, `priority?`, `due_date?` | `PROJECT_EDIT` | modifica un progetto |
| `create_objective` | `project_id`, `title`, `priority`, `description?`, `due_date?` | `OBJECTIVE_CREATE` | aggiunge un obiettivo |
| `update_objective` | `project_id`, `objective_id`, `version`, `title?`, `description?`, `priority?`, `due_date?` | `OBJECTIVE_EDIT_OWN` / `OBJECTIVE_EDIT_OTHERS` | modifica un obiettivo, proprio o di altri |
| `set_objective_done` | `project_id`, `objective_id`, `version`, `done` | `OBJECTIVE_TOGGLE` | spunta o toglie la spunta |
| `delete_objective` | `project_id`, `objective_id`, `version` | `OBJECTIVE_DELETE` | cancella un obiettivo |
| `add_note` | `text`, `project_id?` | `NOTE_CREATE` | aggiunge una nota; senza `project_id`, nella bacheca generale |
| `update_note` | `note_id`, `version`, `text`, `project_id?` | `NOTE_EDIT` | sostituisce il testo di una nota |
| `move_note` | `note_id`, `version`, `project_id` | `NOTE_EDIT` | sposta una nota generale in un progetto |
| `delete_note` | `note_id`, `version`, `project_id?` | `NOTE_DELETE` | cancella una nota |
| `create_document` | `project_id`, `type`, `title`, `content?`, `url?` | `DOCUMENT_CREATE` | crea un documento Markdown o un link |
| `update_document` | `project_id`, `document_id`, `version`, `title?`, `content?`, `url?` | `DOCUMENT_EDIT` | modifica un documento |
| `delete_document` | `project_id`, `document_id`, `version` | `DOCUMENT_DELETE` | cancella un documento |
| `request_file_upload` | `project_id`, `file_name`, `size`, `content_type` | `FILE_UPLOAD` | chiede di caricare un file |
| `confirm_file_upload` | `project_id`, `document_id` | `FILE_UPLOAD` | conferma il caricamento, senza una seconda approvazione |

Nessuno strumento cancella un progetto, approva proposte o cambia i permessi.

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
