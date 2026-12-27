import os
import subprocess
import sys

import httpx2
import pytest
from conftest import CallTool, FakeCore

pytestmark = pytest.mark.anyio


async def test_health(client: httpx2.AsyncClient) -> None:
    response = await client.get("/health", headers={"Host": "127.0.0.1:8000"})
    assert (response.status_code, response.json()) == (200, {"status": "UP"})


async def test_host_diverso_rifiutato(client: httpx2.AsyncClient, core: FakeCore) -> None:
    response = await client.post("/mcp", headers={"Host": "evil.test"}, json={})
    assert response.status_code == 421
    assert core.requests == []


async def test_list_projects(call_tool: CallTool, core: FakeCore) -> None:
    result = await call_tool("list_projects")
    assert result["structuredContent"] == {"result": [{"name": "Casa"}]}
    [request] = core.requests
    assert (request.method, request.url.path) == ("GET", "/api/projects")


@pytest.mark.parametrize("missing", ["CORE_URL", "APP_HOST"])
def test_variabile_mancante(missing: str) -> None:
    env = os.environ | {"CORE_URL": "http://core.test", "APP_HOST": "app.test"}
    del env[missing]
    process = subprocess.run(
        [sys.executable, "-m", "jobtracker_mcp"],
        env=env,
        capture_output=True,
        text=True,
        timeout=30,
    )
    assert process.returncode == 1
    assert process.stderr.strip() == f"Variabile d'ambiente mancante: {missing}"
