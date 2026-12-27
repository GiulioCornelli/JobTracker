import os
from typing import Any

import httpx2
from mcp.server.mcpserver import Context
from mcp.server.mcpserver.exceptions import ToolError

_INVALID_TOKEN = (
    "Token non valido, scaduto o revocato: chiedi all'utente di crearne uno nuovo "
    "nelle impostazioni di Job Tracker."
)
_UNKNOWN = "Esito sconosciuto: la modifica potrebbe essere avvenuta. Rileggi prima di riprovare."
_ERRORS = {
    400: "Dati non validi.",
    403: "Azione vietata dai permessi dell'utente: non riprovare.",
    404: "Elemento non trovato.",
    409: "L'elemento è cambiato nel frattempo: rileggilo e riprova con la nuova version.",
}


def new_client() -> httpx2.AsyncClient:
    return httpx2.AsyncClient(
        base_url=os.environ["CORE_URL"], headers={"Host": os.environ["APP_HOST"]}, timeout=10
    )


async def call(
    ctx: Context,
    method: str,
    path: str,
    *,
    params: dict[str, Any] | None = None,
    body: dict[str, Any] | None = None,
    changes_data: bool = True,
    conflict: str | None = None,
) -> httpx2.Response:
    token = (ctx.headers or {}).get("authorization", "")
    if not token.startswith("Bearer "):
        raise ToolError("Token mancante: configura l'header Authorization del server MCP.")
    # Un header non ASCII farebbe fallire httpx2 con un errore generico.
    if not token.isascii():
        raise ToolError(_INVALID_TOKEN)
    # Una POST che non modifica nulla (nuovo link di caricamento) fallisce come una lettura.
    writes = changes_data and method != "GET"
    try:
        # Client nuovo ogni volta: i cookie del core non passano da un'AI all'altra.
        async with new_client() as client:
            response = await client.request(
                method, path, params=params, json=body, headers={"Authorization": token}
            )
    except httpx2.RequestError:
        # from None: l'eccezione di trasporto può citare gli header.
        raise ToolError(
            _UNKNOWN if writes else "Job Tracker non risponde: riprova più tardi."
        ) from None
    if not response.is_success:
        # Un 5xx (anche 502/504 di Traefik) può arrivare dopo che la scrittura è avvenuta.
        if writes and response.status_code >= 500:
            raise ToolError(_UNKNOWN)
        raise ToolError(_error_message(response, conflict))
    return response


def _error_message(response: httpx2.Response, conflict: str | None) -> str:
    status = response.status_code
    if status == 401:
        return _INVALID_TOKEN
    if status in _ERRORS:
        problem = _json(response)
        if isinstance(problem, dict):
            message = conflict if status == 409 and conflict else _ERRORS[status]
            return f"{message} {problem.get('detail') or ''}".rstrip()
    return f"Errore del core ({status})."


def _json(response: httpx2.Response) -> Any:
    try:
        return response.json()
    except ValueError:
        return None


def _body(response: httpx2.Response, error: str | None = None) -> Any:
    data = _json(response)
    if data is None:
        raise ToolError(error or f"Errore del core ({response.status_code}).")
    return data


async def read(ctx: Context, path: str, **params: Any) -> Any:
    return _body(await call(ctx, "GET", path, params=params or None))


async def read_post(ctx: Context, path: str, *, conflict: str) -> Any:
    """POST che non modifica dati."""
    return _body(await call(ctx, "POST", path, changes_data=False, conflict=conflict))


async def write(
    ctx: Context,
    method: str,
    path: str,
    *,
    params: dict[str, Any] | None = None,
    body: dict[str, Any] | None = None,
    conflict: str | None = None,
) -> dict[str, Any]:
    response = await call(ctx, method, path, params=params, body=body, conflict=conflict)
    if response.status_code == 204:
        return {"esito": "eseguita"}
    if response.status_code == 202:
        return {
            "esito": "proposta",
            "proposalId": _body(response, _UNKNOWN)["proposalId"],
            "messaggio": (
                "Modifica NON eseguita: aspetta l'approvazione dell'utente. Non ripeterla."
            ),
        }
    return {"esito": "eseguita", "elemento": _body(response, _UNKNOWN)}
