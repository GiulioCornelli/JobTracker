import json
from collections.abc import Awaitable, Callable
from typing import Any

import httpx2
import pytest
from conftest import CallTool, FakeCore

pytestmark = pytest.mark.anyio

ListTools = Callable[[], Awaitable[list[dict[str, Any]]]]

P = "7b0f6c1e-0000-4000-8000-000000000001"
D = "7b0f6c1e-0000-4000-8000-000000000002"
FILES = f"/api/projects/{P}/files"
REQUEST = {"project_id": P, "file_name": "a.pdf", "size": 1234, "content_type": "application/pdf"}
DOC = {"project_id": P, "document_id": D}
LINK = {"documentId": D, "uploadUrl": "https://s3.test/x", "headers": {"content-length": "1234"}}
UNKNOWN = "Esito sconosciuto"


def respond(core: FakeCore, status: int, **kwargs: Any) -> None:
    async def handler(request: httpx2.Request) -> httpx2.Response:
        return httpx2.Response(status, **kwargs)

    core.handler = handler


def sent(core: FakeCore) -> list[tuple[str, str, Any]]:
    return [
        (r.method, r.url.path, json.loads(r.content) if r.content else None) for r in core.requests
    ]


@pytest.mark.parametrize(
    ("status", "body", "expected"),
    [
        (201, LINK, {"esito": "eseguita", "elemento": LINK}),
        (202, {"proposalId": "p1", "status": "PENDING"}, {"esito": "proposta", "proposalId": "p1"}),
    ],
)
async def test_request_file_upload(
    call_tool: CallTool,
    core: FakeCore,
    status: int,
    body: dict[str, Any],
    expected: dict[str, Any],
) -> None:
    respond(core, status, json=body)
    result = await call_tool("request_file_upload", **REQUEST)
    assert result["structuredContent"].items() >= expected.items()
    assert sent(core) == [
        ("POST", FILES, {"fileName": "a.pdf", "size": 1234, "contentType": "application/pdf"})
    ]


async def test_list_pending_uploads(call_tool: CallTool, core: FakeCore) -> None:
    respond(core, 200, json=[{"id": D}])
    result = await call_tool("list_pending_uploads", project_id=P)
    assert result["structuredContent"] == {"result": [{"id": D}]}
    assert sent(core) == [("GET", f"{FILES}/pending", None)]


async def test_get_upload_url(call_tool: CallTool, core: FakeCore) -> None:
    respond(core, 200, json=LINK)
    result = await call_tool("get_upload_url", **DOC)
    assert result["structuredContent"] == LINK
    assert sent(core) == [("POST", f"{FILES}/{D}/upload-url", None)]


async def test_confirm_file_upload(call_tool: CallTool, core: FakeCore) -> None:
    respond(core, 200, json={"fileStatus": "READY"})
    result = await call_tool("confirm_file_upload", **DOC)
    assert result["structuredContent"] == {
        "esito": "eseguita",
        "elemento": {"fileStatus": "READY"},
    }
    assert sent(core) == [("POST", f"{FILES}/{D}/confirm", None)]


@pytest.mark.parametrize(
    ("tool", "status", "message"),
    [
        ("get_upload_url", 409, "già caricato"),
        ("get_upload_url", 503, "Errore del core (503)."),
        ("get_upload_url", 403, "vietata dai permessi"),
        ("confirm_file_upload", 409, "non è ancora arrivato"),
        ("confirm_file_upload", 503, UNKNOWN),
        ("confirm_file_upload", 404, "Elemento non trovato"),
    ],
)
async def test_errori(
    call_tool: CallTool, core: FakeCore, tool: str, status: int, message: str
) -> None:
    respond(core, status, json={"detail": "D"})
    result = await call_tool(tool, **DOC)
    assert result["isError"] is True
    assert message in result["content"][0]["text"]
    assert len(core.requests) == 1


@pytest.mark.parametrize(
    ("tool", "arguments"),
    [
        ("get_upload_url", {"project_id": P, "document_id": "../x"}),
        ("confirm_file_upload", {"project_id": "../x", "document_id": D}),
        ("request_file_upload", {"project_id": P, "file_name": "a", "size": 1}),
    ],
)
async def test_argomenti_non_validi(
    call_tool: CallTool, core: FakeCore, tool: str, arguments: dict[str, Any]
) -> None:
    result = await call_tool(tool, **arguments)
    assert result["isError"] is True
    assert core.requests == []


async def test_annotazioni_e_passi(list_tools: ListTools) -> None:
    tools = {tool["name"]: tool for tool in await list_tools()}
    for name, read_only in [
        ("request_file_upload", False),
        ("list_pending_uploads", True),
        ("get_upload_url", True),
        ("confirm_file_upload", False),
    ]:
        assert tools[name]["annotations"]["readOnlyHint"] is read_only, name
        if not read_only:
            assert tools[name]["annotations"]["destructiveHint"] is False, name
    steps = tools["request_file_upload"]["description"]
    order = [steps.index(word) for word in ("approva", "get_upload_url", "confirm_file_upload")]
    assert order == sorted(order)
    assert "curl" in steps and "content-length" in steps
