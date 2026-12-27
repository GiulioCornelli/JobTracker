"""Strumenti di scrittura. Le descrizioni le legge l'AI: dicono solo ciò che il core fa davvero."""

import inspect
from collections.abc import Callable
from typing import Annotated, Any, Literal
from uuid import UUID

from mcp.server.mcpserver import Context
from pydantic import Field

from jobtracker_mcp.core_api import write
from jobtracker_mcp.read_tools import ProjectId

_OUTCOME = """Controlla sempre `esito` nella risposta:
- "eseguita": la modifica è avvenuta;
- "proposta" (con proposalId): i permessi richiedono l'approvazione dell'utente, la modifica
  NON è avvenuta. Non ripeterla; lo stato si legge con list_proposals.
Un errore "vietata dai permessi" significa di non riprovare. Con "Esito sconosciuto" rileggi
prima di riprovare: la modifica potrebbe essere avvenuta.
Una modifica eseguita su un elemento fa decadere le altre proposte in attesa su quell'elemento:
riunisci tutti i cambiamenti in una sola chiamata."""


def describe_write[F: Callable[..., Any]](tool: F) -> F:
    """Aggiunge a ogni descrizione la parte comune sull'esito."""
    tool.__doc__ = f"{inspect.cleandoc(tool.__doc__ or '')}\n\n{_OUTCOME}"
    return tool


def _given(**fields: Any) -> dict[str, Any]:
    """Solo i campi passati: quelli omessi restano invariati. "" va inviato."""
    return {key: value for key, value in fields.items() if value is not None}


def _notes_path(project_id: UUID | None) -> str:
    return "/api/notes" if project_id is None else f"/api/projects/{project_id}/notes"


Status = Literal["IDEA", "IN_PROGRESS", "PAUSED", "DONE"]
Priority = Literal["HIGH", "MEDIUM", "LOW"]

_STATUS = "IDEA = solo un'idea, IN_PROGRESS = in corso, PAUSED = in pausa, DONE = concluso"
_PRIORITY = "HIGH = alta, MEDIUM = media, LOW = bassa"
_KEEP = "Se omesso non cambia. "
_REPLACES = "Il testo inviato sostituisce tutto quello attuale, non si aggiunge. "
_STALE = (
    "Se nel frattempo è cambiata, la scrittura è rifiutata (o, se era diventata una proposta, "
    "la proposta decade): rileggi e rifai."
)

ObjectiveId = Annotated[
    UUID,
    Field(
        description="UUID dell'obiettivo: campo `id` di una voce di `objectives` di get_project "
        "(list_due_objectives lo chiama objectiveId). Deve appartenere al progetto indicato."
    ),
]
DocumentId = Annotated[
    UUID,
    Field(
        description="UUID del documento: campo `id` di una voce di `documents` di get_project. "
        "Deve appartenere al progetto indicato."
    ),
]
NoteId = Annotated[UUID, Field(description="UUID della nota: campo `id` di list_notes.")]
ProjectVersion = Annotated[
    int,
    Field(description=f"Campo `version` di `project` letto con get_project. {_STALE}"),
]
ObjectiveVersion = Annotated[
    int,
    Field(
        description="Campo `version` di quell'obiettivo in `objectives` di get_project (non la "
        f"version del progetto). {_STALE}"
    ),
]
DocumentVersion = Annotated[
    int,
    Field(
        description="Campo `version` di quel documento, da get_project o get_document (non la "
        f"version del progetto). {_STALE}"
    ),
]
NoteVersion = Annotated[
    int, Field(description=f"Campo `version` di quella nota, da list_notes. {_STALE}")
]
NoteLocation = Annotated[
    UUID | None,
    Field(
        description="Dove si trova ORA la nota: il suo campo `projectId` in list_notes. Omettilo "
        "solo se è null (bacheca generale). Se non corrisponde ricevi 'Elemento non trovato'. "
        "Non serve a spostare la nota."
    ),
]
NoteText = Annotated[
    str,
    Field(description="Testo della nota, non vuoto né di soli spazi, al massimo 10000 caratteri."),
]
NewDueDate = Annotated[
    str | None,
    Field(description="Scadenza nel formato yyyy-MM-dd. Se omesso: nessuna scadenza."),
]
EditDueDate = Annotated[
    str | None,
    Field(description=f'Nuova scadenza yyyy-MM-dd. {_KEEP}"" (stringa vuota) toglie la scadenza.'),
]
NewDescription = Annotated[
    str | None,
    Field(description="Descrizione, al massimo 20000 caratteri. Se omesso: senza descrizione."),
]
EditDescription = Annotated[
    str | None,
    Field(
        description=f"Nuova descrizione, al massimo 20000 caratteri. {_REPLACES}{_KEEP}"
        '"" (stringa vuota) la cancella.'
    ),
]


@describe_write
async def create_project(
    name: Annotated[str, Field(description="Nome del progetto, non vuoto, massimo 200 caratteri.")],
    status: Annotated[Status, Field(description=f"Stato: {_STATUS}.")],
    priority: Annotated[Priority, Field(description=f"Priorità: {_PRIORITY}.")],
    ctx: Context,
    description: NewDescription = None,
    due_date: NewDueDate = None,
) -> dict[str, Any]:
    """Crea un nuovo progetto, di proprietà dell'utente.

    Prima controlla con list_projects che non esista già: nomi doppi sono accettati. Per cambiare
    un progetto esistente usa update_project. Questo server non può cancellare progetti.
    Se eseguita, `elemento` è il progetto creato, con id e version.
    """
    body = _given(
        name=name, status=status, priority=priority, description=description, dueDate=due_date
    )
    return await write(ctx, "POST", "/api/projects", body=body)


@describe_write
async def update_project(
    project_id: ProjectId,
    version: ProjectVersion,
    ctx: Context,
    name: Annotated[
        str | None,
        Field(description=f"Nuovo nome, massimo 200 caratteri. {_KEEP}Non può essere vuoto."),
    ] = None,
    description: EditDescription = None,
    status: Annotated[
        Status | None, Field(description=f"Nuovo stato: {_STATUS}. Se omesso resta invariato.")
    ] = None,
    priority: Annotated[
        Priority | None,
        Field(description=f"Nuova priorità: {_PRIORITY}. Se omesso resta invariata."),
    ] = None,
    due_date: EditDueDate = None,
) -> dict[str, Any]:
    """Modifica i dati di un progetto. Passa solo i campi da cambiare.

    Non tocca obiettivi, note e documenti. Se eseguita, `elemento` è il progetto aggiornato: per
    un'altra modifica usa la version che contiene, non quella vecchia.
    """
    body = _given(
        version=version,
        name=name,
        description=description,
        status=status,
        priority=priority,
        dueDate=due_date,
    )
    return await write(ctx, "PATCH", f"/api/projects/{project_id}", body=body)


@describe_write
async def create_objective(
    project_id: ProjectId,
    title: Annotated[str, Field(description="Titolo, non vuoto, massimo 200 caratteri.")],
    priority: Annotated[Priority, Field(description=f"Priorità: {_PRIORITY}.")],
    ctx: Context,
    description: NewDescription = None,
    due_date: NewDueDate = None,
) -> dict[str, Any]:
    """Aggiunge un obiettivo (una cosa da fare) a un progetto. Nasce non fatto.

    Prima controlla con get_project che non esista già. Per annotazioni libere usa add_note.
    Se eseguita, `elemento` è l'obiettivo creato, con id e version.
    """
    body = _given(title=title, priority=priority, description=description, dueDate=due_date)
    return await write(ctx, "POST", f"/api/projects/{project_id}/objectives", body=body)


@describe_write
async def update_objective(
    project_id: ProjectId,
    objective_id: ObjectiveId,
    version: ObjectiveVersion,
    ctx: Context,
    title: Annotated[
        str | None,
        Field(description=f"Nuovo titolo, massimo 200 caratteri. {_KEEP}Non può essere vuoto."),
    ] = None,
    description: EditDescription = None,
    priority: Annotated[
        Priority | None,
        Field(description=f"Nuova priorità: {_PRIORITY}. Se omesso resta invariata."),
    ] = None,
    due_date: EditDueDate = None,
) -> dict[str, Any]:
    """Modifica titolo, descrizione, priorità o scadenza di un obiettivo.

    NON segna l'obiettivo come fatto: per quello usa set_objective_done. Per eliminarlo usa
    delete_objective. Se eseguita, `elemento` è l'obiettivo aggiornato: per un'altra modifica usa
    la version che contiene.
    """
    body = _given(
        version=version, title=title, description=description, priority=priority, dueDate=due_date
    )
    path = f"/api/projects/{project_id}/objectives/{objective_id}"
    return await write(ctx, "PATCH", path, body=body)


@describe_write
async def set_objective_done(
    project_id: ProjectId,
    objective_id: ObjectiveId,
    version: ObjectiveVersion,
    done: Annotated[
        bool,
        Field(description="true = segna come fatto; false = torna da fare (toglie la spunta)."),
    ],
    ctx: Context,
) -> dict[str, Any]:
    """Spunta un obiettivo come fatto, o toglie la spunta. Usalo quando qualcosa è stato completato.

    Cambia solo la spunta: l'obiettivo resta. Per cambiarne testo, priorità o scadenza usa
    update_objective; delete_objective lo elimina e non va usato per dire che è fatto. Se
    eseguita, `elemento` è l'obiettivo aggiornato, con la nuova version.
    """
    path = f"/api/projects/{project_id}/objectives/{objective_id}/done"
    return await write(ctx, "PUT", path, body={"version": version, "done": done})


@describe_write
async def delete_objective(
    project_id: ProjectId,
    objective_id: ObjectiveId,
    version: ObjectiveVersion,
    ctx: Context,
) -> dict[str, Any]:
    """Cancella un obiettivo. Definitivo: non si può ripristinare.

    Solo se l'utente vuole eliminarlo. Se è stato completato usa set_objective_done; se va
    corretto usa update_objective.
    """
    path = f"/api/projects/{project_id}/objectives/{objective_id}"
    return await write(ctx, "DELETE", path, params={"version": version})


@describe_write
async def add_note(
    text: NoteText,
    ctx: Context,
    project_id: Annotated[
        UUID | None,
        Field(
            description="UUID del progetto (campo `id` di list_projects) in cui scrivere la nota. "
            "Se omesso: la nota va nella bacheca generale, fuori da ogni progetto."
        ),
    ] = None,
) -> dict[str, Any]:
    """Aggiunge una nuova nota in un progetto o nella bacheca generale.

    Crea sempre una nota nuova: per cambiare il testo di una esistente usa update_note. Se
    eseguita, `elemento` è la nota creata, con id e version.
    """
    return await write(ctx, "POST", _notes_path(project_id), body={"text": text})


@describe_write
async def update_note(
    note_id: NoteId,
    version: NoteVersion,
    text: Annotated[
        str,
        Field(
            description=f"Nuovo testo completo. {_REPLACES}Per aggiungere qualcosa, invia il "
            "vecchio testo più l'aggiunta. Non vuoto, massimo 10000 caratteri."
        ),
    ],
    ctx: Context,
    project_id: NoteLocation = None,
) -> dict[str, Any]:
    """Sostituisce il testo di una nota esistente, di progetto o generale.

    Non sposta la nota (vedi move_note). Se eseguita, `elemento` è la nota aggiornata, con la
    nuova version.
    """
    path = f"{_notes_path(project_id)}/{note_id}"
    return await write(ctx, "PATCH", path, body={"version": version, "text": text})


@describe_write
async def delete_note(
    note_id: NoteId,
    version: NoteVersion,
    ctx: Context,
    project_id: NoteLocation = None,
) -> dict[str, Any]:
    """Cancella una nota, di progetto o generale. Definitivo: non si può ripristinare."""
    path = f"{_notes_path(project_id)}/{note_id}"
    return await write(ctx, "DELETE", path, params={"version": version})


@describe_write
async def move_note(
    note_id: NoteId,
    version: NoteVersion,
    project_id: Annotated[
        UUID,
        Field(
            description="UUID del progetto di DESTINAZIONE (campo `id` di list_projects). Qui non "
            "indica dove si trova ora la nota."
        ),
    ],
    ctx: Context,
) -> dict[str, Any]:
    """Sposta una nota dalla bacheca generale dentro un progetto.

    Vale solo per le note generali (projectId null in list_notes): con una nota già in un progetto
    ricevi "Elemento non trovato". Non si può spostare tra progetti né riportare in bacheca. La
    nota mantiene id e testo; se eseguita, `elemento` ha il nuovo projectId e la nuova version.
    """
    body = {"version": version, "projectId": str(project_id)}
    return await write(ctx, "PUT", f"/api/notes/{note_id}/project", body=body)


@describe_write
async def create_document(
    project_id: ProjectId,
    type: Annotated[
        Literal["MARKDOWN", "LINK"],
        Field(
            description="MARKDOWN = un testo (richiede content, senza url); LINK = un indirizzo "
            "web (richiede url, senza content). Per caricare un file usa "
            "request_file_upload."
        ),
    ],
    title: Annotated[str, Field(description="Titolo, non vuoto, massimo 200 caratteri.")],
    ctx: Context,
    content: Annotated[
        str | None,
        Field(
            description="Testo Markdown, al massimo 1.000.000 di caratteri. Obbligatorio per "
            'MARKDOWN (può essere "" per un documento vuoto); da omettere per LINK.'
        ),
    ] = None,
    url: Annotated[
        str | None,
        Field(
            description="Indirizzo http o https completo, massimo 2048 caratteri. Obbligatorio "
            "per LINK; da omettere per MARKDOWN."
        ),
    ] = None,
) -> dict[str, Any]:
    """Aggiunge a un progetto un documento di testo (Markdown) o un link.

    Per un appunto breve usa add_note. Per cambiare un documento esistente usa update_document.
    Se eseguita, `elemento` è il documento creato, con id e version.
    """
    body = _given(type=type, title=title, content=content, url=url)
    return await write(ctx, "POST", f"/api/projects/{project_id}/documents", body=body)


@describe_write
async def update_document(
    project_id: ProjectId,
    document_id: DocumentId,
    version: DocumentVersion,
    ctx: Context,
    title: Annotated[
        str | None,
        Field(description=f"Nuovo titolo, massimo 200 caratteri. {_KEEP}Non può essere vuoto."),
    ] = None,
    content: Annotated[
        str | None,
        Field(
            description="Solo per documenti MARKDOWN: nuovo testo completo, al massimo 1.000.000 "
            f"di caratteri. {_REPLACES}Parti dal testo letto con get_document. {_KEEP}"
            '"" (stringa vuota) svuota il documento.'
        ),
    ] = None,
    url: Annotated[
        str | None,
        Field(
            description="Solo per documenti LINK: nuovo indirizzo http o https completo, massimo "
            f'2048 caratteri. {_KEEP}"" non è ammesso.'
        ),
    ] = None,
) -> dict[str, Any]:
    """Modifica un documento esistente. Passa solo i campi da cambiare.

    Campi ammessi secondo il type: MARKDOWN = title e content; LINK = title e url; FILE = solo
    title. Un campo non ammesso è un errore: controlla il type prima, perché una proposta sbagliata
    fallisce solo quando l'utente la approva. Il type non si può cambiare. Se eseguita, `elemento`
    è il documento aggiornato: per un'altra modifica usa la version che contiene.
    """
    body = _given(version=version, title=title, content=content, url=url)
    path = f"/api/projects/{project_id}/documents/{document_id}"
    return await write(ctx, "PATCH", path, body=body)


@describe_write
async def delete_document(
    project_id: ProjectId,
    document_id: DocumentId,
    version: DocumentVersion,
    ctx: Context,
) -> dict[str, Any]:
    """Cancella un documento. Definitivo: non si può ripristinare.

    Vale per MARKDOWN, LINK e FILE; per un FILE viene eliminato anche il file caricato. Per
    correggere un documento usa update_document.
    """
    path = f"/api/projects/{project_id}/documents/{document_id}"
    return await write(ctx, "DELETE", path, params={"version": version})


DELETES = (delete_objective, delete_note, delete_document)
TOOLS = (
    create_project,
    update_project,
    create_objective,
    update_objective,
    set_objective_done,
    add_note,
    update_note,
    move_note,
    create_document,
    update_document,
    *DELETES,
)
