"""Strumenti di lettura. Le descrizioni le legge l'AI: dicono solo ciò che il core fa davvero."""

from typing import Annotated, Any, Literal
from uuid import UUID

from mcp.server.mcpserver import Context
from pydantic import Field

from jobtracker_mcp.core_api import read

ProjectId = Annotated[
    UUID, Field(description="UUID del progetto: è il campo `id` restituito da list_projects.")
]


async def list_projects(ctx: Context) -> list[dict[str, Any]]:
    """Panoramica di tutti i progetti dell'utente. Usalo per primo, per trovare l'id di un progetto.

    Per ogni progetto restituisce: id, name, status (IDEA = solo un'idea, IN_PROGRESS = in corso,
    PAUSED = in pausa, DONE = concluso), priority (HIGH = alta, MEDIUM = media, LOW = bassa),
    doneObjectives, totalObjectives, percentDone (0-100, troncata; 0 se non ci sono obiettivi),
    lastActivityAt (ultima modifica registrata nello storico, altrimenti la creazione), stale
    (true = progetto fermo: non è DONE e non ha attività da più di 21 giorni) e dueDate
    (yyyy-MM-dd o null). Ordine: priorità alta per prima, poi attività più recente.

    NON restituisce la version del progetto, né descrizione, obiettivi o documenti: per questi usa
    get_project. Sola lettura.
    """
    projects: list[dict[str, Any]] = await read(ctx, "/api/projects")
    return projects


async def get_project(project_id: ProjectId, ctx: Context) -> dict[str, Any]:
    """Tutto su un progetto in una sola chiamata: dati, obiettivi ed elenco dei documenti.

    Restituisce {project, objectives, documents}.
    - project: id, name, description, status, priority, dueDate, owner, createdBy, createdAt,
      version. È qui la version del progetto (list_projects non la riporta).
    - objectives: id, title, description, priority, done, dueDate, author, createdAt, version
      (ognuno ha la propria, diversa da quella del progetto). Prima quelli da fare, poi quelli
      fatti; in ogni gruppo per priorità (alta per prima), poi dal più vecchio.
    - documents: id, type (MARKDOWN, LINK o FILE), title, url, author, createdAt, version,
      fileSize, contentType. Dal più recente; i file non ancora caricati del tutto non compaiono
      (i tuoi si vedono con list_pending_uploads).
      Il campo content è sempre null: per leggere il testo di un Markdown o scaricare un file usa
      get_document.

    La version serve a chi modifica o cancella: quella di project per update_project, quella
    dell'obiettivo per update_objective, set_objective_done e delete_objective, quella del
    documento per update_document e delete_document.

    Le note non sono incluse: usa list_notes. Sola lettura.
    """
    base = f"/api/projects/{project_id}"
    return {
        "project": await read(ctx, base),
        "objectives": await read(ctx, f"{base}/objectives"),
        "documents": await read(ctx, f"{base}/documents"),
    }


async def list_notes(
    ctx: Context,
    project_id: Annotated[
        UUID | None,
        Field(
            description="UUID del progetto (campo `id` di list_projects) per le sue note. "
            "Se omesso: solo la bacheca generale, cioè le note che non stanno in nessun progetto."
        ),
    ] = None,
) -> list[dict[str, Any]]:
    """Note di un progetto, oppure della bacheca generale se ometti project_id.

    Le due cose sono separate: senza project_id NON ottieni le note di tutti i progetti. Per avere
    tutto, chiamalo senza argomenti e poi una volta per ogni progetto.

    Per ogni nota: id, projectId (null se è generale), text, author (name e kind: USER = l'utente,
    AI = un assistente), createdAt, version. Ordine: dalla creata più di recente.
    id, version e projectId servono a update_note, delete_note e move_note. Sola lettura.
    """
    path = "/api/notes" if project_id is None else f"/api/projects/{project_id}/notes"
    notes: list[dict[str, Any]] = await read(ctx, path)
    return notes


async def get_document(
    project_id: ProjectId,
    document_id: Annotated[
        UUID,
        Field(
            description="UUID del documento: è il campo `id` di una voce di `documents` restituita "
            "da get_project. Deve appartenere al progetto indicato."
        ),
    ],
    ctx: Context,
) -> dict[str, Any]:
    """Un singolo documento completo: è l'unico modo per leggere il testo o scaricare un file.

    Restituisce id, projectId, type, title, author, createdAt, version e, secondo il type:
    - MARKDOWN: content, il testo intero (può essere lungo, fino a 1.000.000 di caratteri);
    - LINK: url (la pagina collegata non viene scaricata);
    - FILE: contentType, fileSize (byte), fileStatus e downloadUrl, un indirizzo temporaneo da cui
      scaricare il file senza token. Scade: se non funziona più, richiama questo strumento.
      Se fileStatus è PENDING il file non è stato caricato e downloadUrl manca.

    Per il solo elenco dei documenti di un progetto usa get_project. Sola lettura.
    """
    base = f"/api/projects/{project_id}"
    document: dict[str, Any] = await read(ctx, f"{base}/documents/{document_id}")
    # Per un file PENDING il core risponde 409, che all'AI sembrerebbe un conflitto di version.
    if document["type"] == "FILE" and document["fileStatus"] != "PENDING":
        link = await read(ctx, f"{base}/files/{document_id}/download-url")
        document["downloadUrl"] = link["url"]
    return document


async def list_due_objectives(
    ctx: Context,
    within_days: Annotated[
        int,
        Field(
            ge=1,
            le=30,
            description="Quanti giorni avanti guardare a partire da oggi (fuso Europe/Rome), "
            "da 1 a 30. Se omesso: 3.",
        ),
    ] = 3,
) -> list[dict[str, Any]]:
    """Obiettivi di tutti i progetti già scaduti o in scadenza. Usalo per "cosa devo fare adesso?".

    Include solo obiettivi non fatti, con una scadenza, in progetti il cui stato non è DONE;
    quelli già scaduti ci sono sempre. Restano fuori gli obiettivi senza scadenza e le scadenze
    dei progetti stessi (vedi dueDate in list_projects).

    Per ognuno: objectiveId, title, priority, dueDate, projectId, projectName. Ordine: scadenza più
    vicina (o più vecchia) per prima, poi priorità. Non riporta la version: per spuntare
    (set_objective_done) o modificare un obiettivo prendila da get_project. Sola lettura.
    """
    due: list[dict[str, Any]] = await read(ctx, "/api/objectives/due", withinDays=within_days)
    return due


async def get_history(
    project_id: ProjectId,
    ctx: Context,
    limit: Annotated[
        int,
        Field(ge=1, le=200, description="Numero massimo di voci, da 1 a 200. Se omesso: 50."),
    ] = 50,
) -> list[dict[str, Any]]:
    """Storico di un progetto: chi ha cambiato cosa e quando. Dalla modifica più recente.

    Per ogni voce: id, actorId, actor (name e kind: USER o AI), approvedBy (chi ha approvato, se la
    modifica era una proposta; altrimenti null), action (i nomi di list_permissions), targetType
    (PROJECT, OBJECTIVE, NOTE o DOCUMENT), targetId, before (null per le creazioni), after (null
    per le cancellazioni), createdAt.

    Contiene solo modifiche davvero avvenute: le proposte in attesa o rifiutate sono in
    list_proposals. Le note della bacheca generale non compaiono in nessuno storico. Sola lettura.
    """
    history: list[dict[str, Any]] = await read(
        ctx, f"/api/projects/{project_id}/history", limit=limit
    )
    return history


async def list_proposals(
    ctx: Context,
    status: Annotated[
        Literal["PENDING", "APPROVED", "REJECTED", "SUPERSEDED"],
        Field(
            description="PENDING = in attesa della decisione dell'utente; APPROVED = approvata e "
            "applicata; REJECTED = rifiutata; SUPERSEDED = decaduta senza essere applicata, perché "
            "l'elemento è stato nel frattempo modificato o cancellato. Se omesso: PENDING. "
            "Si può chiedere un solo stato per chiamata."
        ),
    ] = "PENDING",
) -> list[dict[str, Any]]:
    """Modifiche proposte dalle AI, nello stato richiesto. Usalo per sapere com'è finita una tua
    proposta, e prima di proporre qualcosa, per non ripetere una richiesta già in attesa.

    Comprende le proposte di tutte le AI dell'utente: guarda actor.name. Per ognuna: id (il
    proposalId ricevuto quando l'hai fatta), actor, action, projectId, targetType, targetId (null
    per le creazioni), before (l'elemento al momento della proposta; null per le creazioni), after
    (la modifica richiesta), status, createdAt. Ordine: dalla più recente.

    Solo l'utente approva o rifiuta, dall'app. Una proposta PENDING NON è ancora applicata. Se è
    REJECTED non riproporla senza che l'utente lo chieda.

    Per FILE_UPLOAD after contiene fileName, size e contentType; se è approvata, il file da
    caricare si trova con list_pending_uploads. Sola lettura.
    """
    proposals: list[dict[str, Any]] = await read(ctx, "/api/proposals", status=status)
    return proposals


async def list_permissions(ctx: Context) -> list[dict[str, Any]]:
    """Cosa l'utente permette alle AI: consultalo prima di modificare, per sapere cosa aspettarti.

    Restituisce una voce {action, level} per ogni azione. level: ALLOWED = eseguita subito;
    ON_APPROVAL = diventa una proposta, applicata solo se l'utente la approva; FORBIDDEN =
    rifiutata, non riprovare. L'utente può cambiare i livelli in qualsiasi momento.

    action:
    - PROJECT_CREATE, PROJECT_EDIT, PROJECT_DELETE: creare, modificare, cancellare progetti (la
      cancellazione non è disponibile in questo server, qualunque sia il livello);
    - OBJECTIVE_CREATE, OBJECTIVE_DELETE: creare, cancellare obiettivi;
    - OBJECTIVE_TOGGLE: spuntare un obiettivo come fatto, o togliere la spunta;
    - OBJECTIVE_EDIT_OWN, OBJECTIVE_EDIT_OTHERS: modificare un obiettivo creato da te, oppure
      creato dall'utente o da un'altra AI;
    - NOTE_CREATE, NOTE_EDIT, NOTE_DELETE: note (NOTE_EDIT vale anche per spostare una nota
      generale in un progetto);
    - DOCUMENT_CREATE, DOCUMENT_EDIT, DOCUMENT_DELETE: documenti;
    - FILE_UPLOAD: caricare file (vedi request_file_upload). Con ON_APPROVAL l'utente approva la
      richiesta prima che tu riceva il link di caricamento.

    Leggere è sempre permesso. Sola lettura.
    """
    permissions: list[dict[str, Any]] = await read(ctx, "/api/permissions")
    return permissions


TOOLS = (
    list_projects,
    get_project,
    list_notes,
    get_document,
    list_due_objectives,
    get_history,
    list_proposals,
    list_permissions,
)
