import re
from collections.abc import Awaitable, Callable
from typing import Any

import httpx2
import pytest
from conftest import CallTool, FakeCore

from jobtracker_mcp.server import mcp

pytestmark = pytest.mark.anyio

ListTools = Callable[[], Awaitable[list[dict[str, Any]]]]

P = "7b0f6c1e-0000-4000-8000-000000000001"
D = "7b0f6c1e-0000-4000-8000-000000000002"
READ_TOOLS = {
    "list_projects",
    "get_project",
    "list_notes",
    "get_document",
    "list_due_objectives",
    "get_history",
    "list_proposals",
    "list_permissions",
}


def answer(core: FakeCore, routes: dict[str, Any]) -> None:
    async def handler(request: httpx2.Request) -> httpx2.Response:
        return httpx2.Response(200, json=routes[request.url.path])

    core.handler = handler


def urls(core: FakeCore) -> list[str]:
    assert all(request.method == "GET" for request in core.requests)
    return [request.url.raw_path.decode() for request in core.requests]


@pytest.mark.parametrize(
    ("tool", "arguments", "url"),
    [
        ("list_projects", {}, "/api/projects"),
        ("list_notes", {}, "/api/notes"),
        ("list_notes", {"project_id": P}, f"/api/projects/{P}/notes"),
        ("list_due_objectives", {}, "/api/objectives/due?withinDays=3"),
        ("list_due_objectives", {"within_days": 30}, "/api/objectives/due?withinDays=30"),
        ("get_history", {"project_id": P}, f"/api/projects/{P}/history?limit=50"),
        ("get_history", {"project_id": P, "limit": 200}, f"/api/projects/{P}/history?limit=200"),
        ("list_proposals", {}, "/api/proposals?status=PENDING"),
        ("list_proposals", {"status": "SUPERSEDED"}, "/api/proposals?status=SUPERSEDED"),
        ("list_permissions", {}, "/api/permissions"),
    ],
)
async def test_letture(
    call_tool: CallTool, core: FakeCore, tool: str, arguments: dict[str, Any], url: str
) -> None:
    answer(core, {url.split("?")[0]: [{"id": "1"}]})
    result = await call_tool(tool, **arguments)
    assert result["structuredContent"] == {"result": [{"id": "1"}]}
    assert urls(core) == [url]


async def test_get_project(call_tool: CallTool, core: FakeCore) -> None:
    base = f"/api/projects/{P}"
    answer(
        core,
        {base: {"version": 4}, f"{base}/objectives": [{"o": 1}], f"{base}/documents": []},
    )
    result = await call_tool("get_project", project_id=P)
    assert result["structuredContent"] == {
        "project": {"version": 4},
        "objectives": [{"o": 1}],
        "documents": [],
    }
    assert urls(core) == [base, f"{base}/objectives", f"{base}/documents"]


@pytest.mark.parametrize(
    ("document", "download"),
    [
        ({"type": "MARKDOWN", "content": "# x", "fileStatus": None}, False),
        ({"type": "LINK", "url": "https://x.test", "fileStatus": None}, False),
        ({"type": "FILE", "fileStatus": "PENDING"}, False),
        ({"type": "FILE", "fileStatus": "READY"}, True),
    ],
)
async def test_get_document(
    call_tool: CallTool, core: FakeCore, document: dict[str, Any], download: bool
) -> None:
    path = f"/api/projects/{P}/documents/{D}"
    link = f"/api/projects/{P}/files/{D}/download-url"
    answer(core, {path: document, link: {"url": "https://garage.test/f", "expiresInSeconds": 60}})
    result = await call_tool("get_document", project_id=P, document_id=D)
    extra = {"downloadUrl": "https://garage.test/f"} if download else {}
    assert result["structuredContent"] == document | extra
    assert urls(core) == ([path, link] if download else [path])


@pytest.mark.parametrize(
    ("tool", "arguments"),
    [
        ("get_project", {"project_id": "../permissions"}),
        ("list_notes", {"project_id": "../permissions"}),
        ("get_history", {"project_id": "../permissions"}),
        ("get_document", {"project_id": P, "document_id": "../x"}),
        ("list_due_objectives", {"within_days": 0}),
        ("list_due_objectives", {"within_days": 31}),
        ("get_history", {"project_id": P, "limit": 0}),
        ("get_history", {"project_id": P, "limit": 201}),
        ("list_proposals", {"status": "DONE"}),
    ],
)
async def test_argomenti_non_validi(
    call_tool: CallTool, core: FakeCore, tool: str, arguments: dict[str, Any]
) -> None:
    result = await call_tool(tool, **arguments)
    assert result["isError"] is True
    assert core.requests == []


async def test_letture_in_sola_lettura(list_tools: ListTools) -> None:
    tools = {tool["name"]: tool for tool in await list_tools()}
    assert tools.keys() >= READ_TOOLS
    for name in READ_TOOLS:
        assert tools[name]["annotations"]["readOnlyHint"] is True, name


# Valgono per tutti gli strumenti, anche quelli aggiunti dopo.
async def test_tutto_descritto_e_nessun_nome_inventato(list_tools: ListTools) -> None:
    tools = await list_tools()
    texts = [mcp.instructions or ""]
    for tool in tools:
        assert tool.get("description"), tool["name"]
        texts.append(tool["description"])
        for name, schema in tool["inputSchema"].get("properties", {}).items():
            assert schema.get("description"), f"{tool['name']}.{name}"
            texts.append(schema["description"])
    verbs = "list|get|create|update|set|delete|add|move|upload|request|confirm"
    # Uno strumento con un verbo nuovo deve allargare l'elenco, altrimenti le citazioni sfuggono.
    assert {tool["name"].split("_")[0] for tool in tools} <= set(verbs.split("|"))
    mentioned = set(re.findall(rf"\b(?:{verbs})_[a-z_]+", " ".join(texts)))
    assert mentioned <= {tool["name"] for tool in tools}
