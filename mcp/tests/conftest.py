from collections.abc import AsyncIterator, Awaitable, Callable
from functools import partial
from typing import Any

import httpx2
import pytest

from jobtracker_mcp.server import create_app

Handler = Callable[[httpx2.Request], Awaitable[httpx2.Response]]
CallTool = Callable[..., Awaitable[dict[str, Any]]]


class FakeCore:
    """Core finto: registra le richieste e risponde con `handler`."""

    def __init__(self) -> None:
        self.requests: list[httpx2.Request] = []
        self.handler: Handler = self.ok

    async def ok(self, request: httpx2.Request) -> httpx2.Response:
        return httpx2.Response(200, json=[{"name": "Casa"}])

    async def __call__(self, request: httpx2.Request) -> httpx2.Response:
        self.requests.append(request)
        return await self.handler(request)


@pytest.fixture
def anyio_backend() -> str:
    return "asyncio"


@pytest.fixture
def core(monkeypatch: pytest.MonkeyPatch) -> FakeCore:
    fake = FakeCore()
    monkeypatch.setenv("CORE_URL", "http://core.test")
    monkeypatch.setenv("APP_HOST", "app.test")
    # Così gira il vero new_client; chi passa transport= (il client di test) non è toccato.
    monkeypatch.setattr(
        httpx2, "AsyncClient", partial(httpx2.AsyncClient, transport=httpx2.MockTransport(fake))
    )
    return fake


@pytest.fixture
async def client(core: FakeCore) -> AsyncIterator[httpx2.AsyncClient]:
    app = create_app()
    async with (
        app.router.lifespan_context(app),
        httpx2.AsyncClient(
            transport=httpx2.ASGITransport(app=app), base_url="http://app.test"
        ) as c,
    ):
        yield c


@pytest.fixture
def call_tool(client: httpx2.AsyncClient) -> CallTool:
    async def call(
        name: str, /, token: str | None = "Bearer A", **arguments: Any
    ) -> dict[str, Any]:
        headers = {
            "Accept": "application/json, text/event-stream",
            "MCP-Protocol-Version": "2025-11-25",
        }
        if token is not None:
            headers["Authorization"] = token
        response = await client.post(
            "/mcp",
            headers=headers,
            json={
                "jsonrpc": "2.0",
                "id": 1,
                "method": "tools/call",
                "params": {"name": name, "arguments": arguments},
            },
        )
        assert response.status_code == 200, response.text
        result: dict[str, Any] = response.json()["result"]
        return result

    return call


@pytest.fixture
def list_tools(client: httpx2.AsyncClient) -> Callable[[], Awaitable[list[dict[str, Any]]]]:
    async def call() -> list[dict[str, Any]]:
        response = await client.post(
            "/mcp",
            headers={
                "Accept": "application/json, text/event-stream",
                "MCP-Protocol-Version": "2025-11-25",
            },
            json={"jsonrpc": "2.0", "id": 1, "method": "tools/list"},
        )
        tools: list[dict[str, Any]] = response.json()["result"]["tools"]
        return tools

    return call
