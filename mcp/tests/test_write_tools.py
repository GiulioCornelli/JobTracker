import json
from collections.abc import Awaitable, Callable
from typing import Any

import httpx2
import pytest
from conftest import CallTool, FakeCore

pytestmark = pytest.mark.anyio

ListTools = Callable[[], Awaitable[list[dict[str, Any]]]]

P = "7b0f6c1e-0000-4000-8000-000000000001"
X = "7b0f6c1e-0000-4000-8000-000000000002"
PROJECT = f"/api/projects/{P}"
OBJECTIVE = f"{PROJECT}/objectives/{X}"
UNKNOWN = "Esito sconosciuto: la modifica potrebbe essere avvenuta. Rileggi prima di riprovare."
DELETES = {"delete_objective", "delete_note", "delete_document"}
EDITS = {
    "create_project",
    "update_project",
    "create_objective",
    "update_objective",
    "set_objective_done",
    "add_note",
    "update_note",
    "move_note",
    "create_document",
    "update_document",
}

Body = dict[str, Any] | None


def respond(core: FakeCore, status: int, **kwargs: Any) -> None:
    async def handler(request: httpx2.Request) -> httpx2.Response:
        return httpx2.Response(status, **kwargs)

    core.handler = handler


CASES: list[tuple[str, dict[str, Any], str, str, Body]] = [
    (
        "create_project",
        {"name": "Casa", "status": "IDEA", "priority": "LOW"},
        "POST",
        "/api/projects",
        {"name": "Casa", "status": "IDEA", "priority": "LOW"},
    ),
    (
        "create_project",
        {
            "name": "Casa",
            "status": "PAUSED",
            "priority": "HIGH",
            "description": "d",
            "due_date": "2027-01-31",
        },
        "POST",
        "/api/projects",
        {
            "name": "Casa",
            "status": "PAUSED",
            "priority": "HIGH",
            "description": "d",
            "dueDate": "2027-01-31",
        },
    ),
    (
        "update_project",
        {"project_id": P, "version": 3, "priority": "HIGH"},
        "PATCH",
        PROJECT,
        {"version": 3, "priority": "HIGH"},
    ),
    (
        "update_project",
        {
            "project_id": P,
            "version": 3,
            "name": "n",
            "description": "",
            "status": "DONE",
            "due_date": "",
        },
        "PATCH",
        PROJECT,
        {"version": 3, "name": "n", "description": "", "status": "DONE", "dueDate": ""},
    ),
    (
        "create_objective",
        {"project_id": P, "title": "t", "priority": "MEDIUM"},
        "POST",
        f"{PROJECT}/objectives",
        {"title": "t", "priority": "MEDIUM"},
    ),
    (
        "update_objective",
        {"project_id": P, "objective_id": X, "version": 0, "title": "t", "due_date": ""},
        "PATCH",
        OBJECTIVE,
        {"version": 0, "title": "t", "dueDate": ""},
    ),
    (
        "set_objective_done",
        {"project_id": P, "objective_id": X, "version": 2, "done": False},
        "PUT",
        f"{OBJECTIVE}/done",
        {"version": 2, "done": False},
    ),
    (
        "delete_objective",
        {"project_id": P, "objective_id": X, "version": 2},
        "DELETE",
        f"{OBJECTIVE}?version=2",
        None,
    ),
    ("add_note", {"text": "x"}, "POST", "/api/notes", {"text": "x"}),
    ("add_note", {"text": "x", "project_id": P}, "POST", f"{PROJECT}/notes", {"text": "x"}),
    (
        "update_note",
        {"note_id": X, "version": 1, "text": "x"},
        "PATCH",
        f"/api/notes/{X}",
        {"version": 1, "text": "x"},
    ),
    (
        "update_note",
        {"note_id": X, "version": 1, "text": "x", "project_id": P},
        "PATCH",
        f"{PROJECT}/notes/{X}",
        {"version": 1, "text": "x"},
    ),
    ("delete_note", {"note_id": X, "version": 1}, "DELETE", f"/api/notes/{X}?version=1", None),
    (
        "delete_note",
        {"note_id": X, "version": 1, "project_id": P},
        "DELETE",
        f"{PROJECT}/notes/{X}?version=1",
        None,
    ),
    (
        "move_note",
        {"note_id": X, "version": 1, "project_id": P},
        "PUT",
        f"/api/notes/{X}/project",
        {"version": 1, "projectId": P},
    ),
    (
        "create_document",
        {"project_id": P, "type": "MARKDOWN", "title": "t", "content": ""},
        "POST",
        f"{PROJECT}/documents",
        {"type": "MARKDOWN", "title": "t", "content": ""},
    ),
    (
        "create_document",
        {"project_id": P, "type": "LINK", "title": "t", "url": "https://x.test"},
        "POST",
        f"{PROJECT}/documents",
        {"type": "LINK", "title": "t", "url": "https://x.test"},
    ),
    (
        "update_document",
        {"project_id": P, "document_id": X, "version": 4, "content": "c"},
        "PATCH",
        f"{PROJECT}/documents/{X}",
        {"version": 4, "content": "c"},
    ),
    (
        "update_document",
        {"project_id": P, "document_id": X, "version": 4, "title": "t", "url": "https://x.test"},
        "PATCH",
        f"{PROJECT}/documents/{X}",
        {"version": 4, "title": "t", "url": "https://x.test"},
    ),
    (
        "delete_document",
        {"project_id": P, "document_id": X, "version": 4},
        "DELETE",
        f"{PROJECT}/documents/{X}?version=4",
        None,
    ),
]


@pytest.mark.parametrize(("tool", "arguments", "method", "url", "body"), CASES)
async def test_richiesta(
    call_tool: CallTool,
    core: FakeCore,
    tool: str,
    arguments: dict[str, Any],
    method: str,
    url: str,
    body: Body,
) -> None:
    respond(core, 200, json={"version": 9})
    result = await call_tool(tool, **arguments)
    assert result["structuredContent"] == {"esito": "eseguita", "elemento": {"version": 9}}
    [request] = core.requests
    assert (request.method, request.url.raw_path.decode()) == (method, url)
    assert (json.loads(request.content) if request.content else None) == body


@pytest.mark.parametrize(
    ("status", "kwargs", "expected"),
    [
        (201, {"json": {"id": "1"}}, {"esito": "eseguita", "elemento": {"id": "1"}}),
        (204, {}, {"esito": "eseguita"}),
        (
            202,
            {"json": {"proposalId": "p1", "status": "PENDING"}},
            {
                "esito": "proposta",
                "proposalId": "p1",
                "messaggio": "Modifica NON eseguita: aspetta l'approvazione dell'utente. "
                "Non ripeterla.",
            },
        ),
    ],
)
async def test_esito(
    call_tool: CallTool,
    core: FakeCore,
    status: int,
    kwargs: dict[str, Any],
    expected: dict[str, Any],
) -> None:
    respond(core, status, **kwargs)
    result = await call_tool("add_note", text="x")
    assert result["structuredContent"] == expected


@pytest.mark.parametrize(
    ("status", "kwargs", "message"),
    [
        (403, {"json": {"detail": "D"}}, "Azione vietata dai permessi dell'utente"),
        (409, {"json": {"detail": "D"}}, "L'elemento è cambiato nel frattempo"),
        (500, {"json": {"detail": "D"}}, UNKNOWN),
        (502, {"text": "Bad Gateway"}, UNKNOWN),
        (504, {}, UNKNOWN),
        (200, {"text": "<html>"}, UNKNOWN),
        (201, {}, UNKNOWN),
        (202, {"text": "x"}, UNKNOWN),
    ],
)
async def test_errore_in_scrittura(
    call_tool: CallTool, core: FakeCore, status: int, kwargs: dict[str, Any], message: str
) -> None:
    respond(core, status, **kwargs)
    result = await call_tool("add_note", text="x")
    assert result["isError"] is True
    assert message in result["content"][0]["text"]
    assert len(core.requests) == 1


async def test_timeout_in_scrittura(call_tool: CallTool, core: FakeCore) -> None:
    async def handler(request: httpx2.Request) -> httpx2.Response:
        raise httpx2.ReadTimeout("lento", request=request)

    core.handler = handler
    result = await call_tool("add_note", text="x")
    assert UNKNOWN in result["content"][0]["text"]
    assert len(core.requests) == 1


@pytest.mark.parametrize(
    ("tool", "arguments"),
    [
        ("create_document", {"project_id": P, "type": "FILE", "title": "t"}),
        ("create_project", {"name": "n", "status": "OPEN", "priority": "LOW"}),
        ("update_project", {"project_id": P}),
        ("update_project", {"project_id": "../permissions", "version": 1}),
        ("delete_note", {"note_id": "../x", "version": 1}),
    ],
)
async def test_argomenti_non_validi(
    call_tool: CallTool, core: FakeCore, tool: str, arguments: dict[str, Any]
) -> None:
    result = await call_tool(tool, **arguments)
    assert result["isError"] is True
    assert core.requests == []


async def test_annotazioni(list_tools: ListTools) -> None:
    tools = {tool["name"]: tool for tool in await list_tools()}
    assert tools.keys() >= EDITS | DELETES
    assert "delete_project" not in tools
    for name in EDITS | DELETES:
        assert tools[name]["annotations"]["readOnlyHint"] is False, name
        assert tools[name]["annotations"]["destructiveHint"] is (name in DELETES), name
    for name in EDITS | DELETES:
        assert "NON è avvenuta" in tools[name]["description"], name
