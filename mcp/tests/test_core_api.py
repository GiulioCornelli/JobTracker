import logging
from types import SimpleNamespace
from typing import Any, cast

import anyio
import httpx2
import pytest
from conftest import CallTool, FakeCore
from mcp.server.mcpserver import Context
from mcp.server.mcpserver.exceptions import ToolError

from jobtracker_mcp import core_api

pytestmark = pytest.mark.anyio

TOKEN = "Bearer segretissimo"
INVALID = (
    "Token non valido, scaduto o revocato: chiedi all'utente di crearne uno nuovo "
    "nelle impostazioni di Job Tracker."
)
UNKNOWN = "Esito sconosciuto: la modifica potrebbe essere avvenuta. Rileggi prima di riprovare."


def context(token: str | None = TOKEN) -> Context:
    headers = {} if token is None else {"authorization": token}
    return cast(Context, SimpleNamespace(headers=headers))


def respond(core: FakeCore, status: int, **kwargs: Any) -> None:
    async def handler(request: httpx2.Request) -> httpx2.Response:
        return httpx2.Response(status, **kwargs)

    core.handler = handler


@pytest.mark.parametrize("token", [None, "", "Basic abc", "segretissimo"])
async def test_token_mancante(core: FakeCore, token: str | None) -> None:
    with pytest.raises(ToolError) as error:
        await core_api.read(context(token), "/api/projects")
    assert str(error.value) == "Token mancante: configura l'header Authorization del server MCP."
    assert core.requests == []


async def test_token_non_ascii(core: FakeCore) -> None:
    with pytest.raises(ToolError) as error:
        await core_api.read(context("Bearer è"), "/api/projects")
    assert str(error.value) == INVALID
    assert core.requests == []


@pytest.mark.parametrize(
    ("status", "message"),
    [
        (401, INVALID),
        (403, "Azione vietata dai permessi dell'utente: non riprovare. Dettaglio"),
        (404, "Elemento non trovato. Dettaglio"),
        (
            409,
            "L'elemento è cambiato nel frattempo: rileggilo e riprova con la nuova version. "
            "Dettaglio",
        ),
        (400, "Dati non validi. Dettaglio"),
        (500, "Errore del core (500)."),
        (302, "Errore del core (302)."),
    ],
)
async def test_errori_del_core(core: FakeCore, status: int, message: str) -> None:
    respond(core, status, json={"detail": "Dettaglio"})
    with pytest.raises(ToolError) as error:
        await core_api.read(context(), "/api/projects")
    assert str(error.value) == message


@pytest.mark.parametrize(
    ("status", "kwargs", "message"),
    [
        (401, {}, INVALID),
        (404, {"text": "404 page not found"}, "Errore del core (404)."),
        (400, {"json": {"title": "Bad Request"}}, "Dati non validi."),
        (409, {"json": []}, "Errore del core (409)."),
        (200, {"text": "<html>"}, "Errore del core (200)."),
    ],
)
async def test_risposte_senza_detail_o_non_json(
    core: FakeCore, status: int, kwargs: dict[str, Any], message: str
) -> None:
    respond(core, status, **kwargs)
    with pytest.raises(ToolError) as error:
        await core_api.read(context(), "/api/projects")
    assert str(error.value) == message


@pytest.mark.parametrize("exception", [httpx2.ConnectError, httpx2.ReadTimeout])
@pytest.mark.parametrize(
    ("method", "message"),
    [("GET", "Job Tracker non risponde: riprova più tardi."), ("POST", UNKNOWN)],
)
async def test_core_irraggiungibile(
    core: FakeCore, exception: type[httpx2.RequestError], method: str, message: str
) -> None:
    async def handler(request: httpx2.Request) -> httpx2.Response:
        raise exception(f"guasto {TOKEN}", request=request)

    core.handler = handler
    with pytest.raises(ToolError) as error:
        await core_api.call(context(), method, "/api/projects")
    assert str(error.value) == message
    assert len(core.requests) == 1  # nessun nuovo tentativo


async def test_richiesta_al_core(core: FakeCore) -> None:
    await core_api.call(context(), "POST", "/api/projects", params={"a": 1}, body={"name": "Casa"})
    [request] = core.requests
    assert request.headers["authorization"] == TOKEN
    assert request.headers["host"] == "app.test"
    assert str(request.url) == "http://core.test/api/projects?a=1"
    assert request.content == b'{"name":"Casa"}'
    assert request.extensions["timeout"]["read"] == 10


async def test_read_con_parametri(core: FakeCore) -> None:
    assert await core_api.read(context(), "/api/proposals", status="PENDING") == [{"name": "Casa"}]
    assert core.requests[0].url.query == b"status=PENDING"


@pytest.mark.parametrize("status", [200, 201])
async def test_write_eseguita(core: FakeCore, status: int) -> None:
    respond(core, status, json={"id": "1"})
    result = await core_api.write(context(), "POST", "/api/notes", body={"text": "x"})
    assert result == {"esito": "eseguita", "elemento": {"id": "1"}}


async def test_write_senza_corpo(core: FakeCore) -> None:
    respond(core, 204)
    result = await core_api.write(context(), "DELETE", "/api/notes/1", params={"version": 1})
    assert result == {"esito": "eseguita"}


async def test_write_proposta(core: FakeCore) -> None:
    respond(core, 202, json={"proposalId": "p1", "status": "PENDING"})
    assert await core_api.write(context(), "POST", "/api/notes") == {
        "esito": "proposta",
        "proposalId": "p1",
        "messaggio": "Modifica NON eseguita: aspetta l'approvazione dell'utente. Non ripeterla.",
    }


@pytest.mark.parametrize("status", [200, 401, 500])
async def test_token_mai_esposto(
    core: FakeCore, call_tool: CallTool, caplog: pytest.LogCaptureFixture, status: int
) -> None:
    caplog.set_level(logging.DEBUG)
    respond(core, status, json=[])
    result = await call_tool("list_projects", token=TOKEN)
    assert result["isError"] is (status != 200)
    assert core.requests[0].headers["authorization"] == TOKEN
    assert "segretissimo" not in str(result)
    assert "segretissimo" not in caplog.text


async def test_token_mancante_dallo_strumento(core: FakeCore, call_tool: CallTool) -> None:
    result = await call_tool("list_projects", token=None)
    assert result["isError"] is True
    assert "Token mancante" in result["content"][0]["text"]
    assert core.requests == []


async def test_token_di_due_ai_insieme(core: FakeCore, call_tool: CallTool) -> None:
    async def handler(request: httpx2.Request) -> httpx2.Response:
        await anyio.sleep(0.01)  # le chiamate si accavallano
        owner = request.headers["authorization"].removeprefix("Bearer ")
        return httpx2.Response(
            200, json=[{"owner": owner}], headers={"Set-Cookie": f"XSRF-TOKEN={owner}; Path=/"}
        )

    core.handler = handler
    owners: dict[int, str] = {}

    async def one(i: int) -> None:
        result = await call_tool("list_projects", token=f"Bearer {'AB'[i % 2]}")
        owners[i] = result["structuredContent"]["result"][0]["owner"]

    # Due giri: il secondo parte quando i cookie del primo sono già arrivati.
    for start in (0, 10):
        async with anyio.create_task_group() as group:
            for i in range(start, start + 10):
                group.start_soon(one, i)

    assert owners == {i: "AB"[i % 2] for i in range(20)}
    assert len(core.requests) == 20
    assert not any("cookie" in request.headers for request in core.requests)
