"""Caricamento di file: richiesta, consenso, link, conferma. Il file non passa da qui."""

from typing import Annotated, Any
from uuid import UUID

from mcp.server.mcpserver import Context
from pydantic import Field

from jobtracker_mcp.core_api import read, read_post, write
from jobtracker_mcp.read_tools import ProjectId
from jobtracker_mcp.write_tools import describe_write

PendingId = Annotated[
    UUID,
    Field(
        description="UUID del file in sospeso: campo `id` di list_pending_uploads (è il "
        "`documentId` restituito insieme al link). Deve essere un caricamento tuo."
    ),
]


def _files(project_id: UUID) -> str:
    return f"/api/projects/{project_id}/files"


@describe_write
async def request_file_upload(
    project_id: ProjectId,
    file_name: Annotated[
        str,
        Field(
            description="Nome del file con estensione, per esempio relazione.pdf. Diventa il "
            "titolo del documento. Non vuoto, massimo 200 caratteri."
        ),
    ],
    size: Annotated[
        int,
        Field(
            description="Dimensione ESATTA del file in byte (per esempio `wc -c < file`), da 1 a "
            "5368709120 (5 GiB). Il file inviato deve avere proprio questa dimensione."
        ),
    ],
    content_type: Annotated[
        str,
        Field(
            description="Tipo MIME nella forma tipo/sottotipo, senza parametri, per esempio "
            "application/pdf, image/png, text/plain. La PUT deve usare lo stesso."
        ),
    ],
    ctx: Context,
) -> dict[str, Any]:
    """Primo passo per allegare un file a un progetto. Questo strumento NON riceve il contenuto.

    I passi, in ordine:
    1. request_file_upload: dichiari nome, dimensione e tipo.
    2. L'utente approva la richiesta nell'app. Con esito "proposta" fermati e diglielo; controlla
       con list_proposals: PENDING = aspetta, non ripetere la richiesta; REJECTED = non caricare e
       non richiederlo di nuovo; APPROVED = prosegui.
    3. Trovi il file con list_pending_uploads, chiedi il link con get_upload_url e mandi il
       contenuto con una PUT a uploadUrl.
    4. confirm_file_upload. Senza conferma il file non compare tra i documenti.

    Se i permessi sono "consentita" l'esito è "eseguita" ed `elemento` contiene già documentId,
    uploadUrl, headers ed expiresInSeconds: fai subito la PUT, poi il passo 4.

    La PUT: corpo = il file così com'è (niente multipart o base64), con TUTTI gli header ricevuti
    in `headers` (content-type e content-length) e SENZA Authorization: al link non va mai il tuo
    token. L'header host non è tra quelli ricevuti, lo mette il client. Esempio con curl:
    curl --fail --upload-file relazione.pdf -H 'content-type: application/pdf' \\
      -H 'content-length: 48213' 'UPLOADURL'
    Il link scade dopo expiresInSeconds secondi; se è scaduto, chiedine un altro con
    get_upload_url.

    Prima di richiedere controlla list_pending_uploads e list_proposals, per non creare doppioni.
    Con "Esito sconosciuto" controlla gli stessi due elenchi invece di ripetere la richiesta.
    """
    body = {"fileName": file_name, "size": size, "contentType": content_type}
    return await write(ctx, "POST", _files(project_id), body=body)


async def list_pending_uploads(project_id: ProjectId, ctx: Context) -> list[dict[str, Any]]:
    """I tuoi file di un progetto approvati ma non ancora caricati e confermati.

    Per ognuno: id, fileName, size, contentType, createdAt. Dal più recente. Ci sono solo i
    caricamenti richiesti da te, non quelli di altre AI o dell'utente. Una richiesta ancora da
    approvare NON compare qui: la trovi con list_proposals.

    Per proseguire: get_upload_url, PUT del file, confirm_file_upload. Sola lettura.
    """
    pending: list[dict[str, Any]] = await read(ctx, f"{_files(project_id)}/pending")
    return pending


async def get_upload_url(
    project_id: ProjectId, document_id: PendingId, ctx: Context
) -> dict[str, Any]:
    """Un nuovo link di caricamento per un tuo file in sospeso (dopo l'approvazione dell'utente).

    Restituisce documentId, uploadUrl, headers ed expiresInSeconds. Non modifica dati: puoi
    richiamarlo quando il link è scaduto.

    Poi fai una PUT a uploadUrl con il file come corpo (niente multipart o base64), copiando TUTTI
    gli header di `headers` e SENZA Authorization né il tuo token. L'header host non è tra quelli
    ricevuti, lo mette il client. content-length deve essere la dimensione dichiarata; content-type
    quello dichiarato. Esempio:
    curl --fail --upload-file relazione.pdf -H 'content-type: application/pdf' \\
      -H 'content-length: 48213' 'UPLOADURL'
    Se la PUT riesce, chiama confirm_file_upload.
    """
    link: dict[str, Any] = await read_post(
        ctx,
        f"{_files(project_id)}/{document_id}/upload-url",
        conflict="Il file risulta già caricato e confermato: non serve un nuovo link.",
    )
    return link


async def confirm_file_upload(
    project_id: ProjectId, document_id: PendingId, ctx: Context
) -> dict[str, Any]:
    """Ultimo passo: conferma che la PUT è riuscita, così il file compare tra i documenti.

    Chiamalo solo dopo una PUT andata a buon fine. Non serve un'altra approvazione: il consenso è
    quello dato al caricamento (se intanto l'utente ha vietato i caricamenti, è rifiutato).
    Restituisce {esito: "eseguita", elemento: il documento con fileStatus READY}. Ripeterlo su un
    tuo file già confermato non fa danni. Con "Esito sconosciuto" puoi richiamarlo.
    """
    return await write(
        ctx,
        "POST",
        f"{_files(project_id)}/{document_id}/confirm",
        conflict="Conferma non riuscita: il file non è ancora arrivato (fai prima la PUT al link) "
        "oppure è cambiato nel frattempo. Controlla e riprova la conferma.",
    )


READS = (list_pending_uploads, get_upload_url)
WRITES = (request_file_upload, confirm_file_upload)
