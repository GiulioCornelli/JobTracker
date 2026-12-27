import os
import sys

import uvicorn

from jobtracker_mcp.server import create_app


def main() -> None:
    for name in ("CORE_URL", "APP_HOST"):
        if not os.environ.get(name):
            sys.exit(f"Variabile d'ambiente mancante: {name}")
    # In ascolto su tutte le interfacce: nel container lo raggiunge solo Traefik.
    uvicorn.run(create_app(), host="0.0.0.0", port=8000)


if __name__ == "__main__":
    main()
