<!-- Logo: add docs/img/logo.svg here -->

<h1 align="center">Job Tracker</h1>

<h3 align="center">Always know where your projects stand.</h3>
<p align="center">A web app you install on your PC or server with Docker. Open source, AGPL-3.0.</p>

<p align="center">
  <a href="#install"><b>Install</b></a> · <a href="#what-you-can-do-with-it">What you can do with it</a> ·
  <a href="#ai-assistants">AI assistants</a> · <a href="#architecture">Architecture</a> ·
  <a href="#documentation">Documentation</a> · <a href="#license">License</a>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Job_Tracker-1.0.0-D97757" alt="Job Tracker 1.0.0">
  <img src="https://img.shields.io/badge/Java-25-orange?logo=openjdk&logoColor=white" alt="Java 25">
  <img src="https://img.shields.io/badge/MCP-Model_Context_Protocol-000000?logo=modelcontextprotocol&logoColor=white" alt="MCP, Model Context Protocol">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-AGPL--3.0-blue" alt="AGPL-3.0 license"></a>
</p>

<p align="center"><sub><a href="README.md">Italiano</a> · <b>English</b></sub></p>

Job Tracker is a web app that keeps your projects in one place, with objectives, due dates, notes and
documents. Open it to see what is done, what is left and what has stalled. An AI assistant such as
Claude Code can read and update it through MCP, the protocol AIs use to reach external tools. You
decide which changes it can make alone and which need your approval first.

## Install

You need Docker with Docker Compose v2, `git`, `openssl` and a free port 80.

1. Get the code, create the configuration and generate the keys the app uses to sign tokens:

   ```bash
   git clone https://github.com/GiulioCornelli/JobTracker.git
   cd JobTracker
   cp .env.example .env
   ./genera-segreti.sh
   ```

2. In `.env`, fill in `GARAGE_RPC_SECRET`, `GARAGE_ADMIN_TOKEN`, `CORE_DB_PASSWORD`,
   `JOBTRACKER_USER_NAME` and `JOBTRACKER_USER_PASSWORD` (at least 12 characters). Generate the first
   with `openssl rand -hex 32`, the second with `openssl rand -base64 32` and the database password
   with `openssl rand -hex 16`.

3. Set up Garage, the file storage:

   ```bash
   docker compose up -d garage
   ./garage/init.sh
   ```

   The script prints a **Key ID** and a **Secret key**: copy them into `.env` as `GARAGE_ACCESS_KEY_ID`
   and `GARAGE_SECRET_ACCESS_KEY`. The secret is shown only this once.

4. Start everything:

   ```bash
   docker compose up -d --build
   ```

Open `http://localhost` and sign in with the name and password from `.env`: you land on the home page,
with your projects grouped by status. Right after startup the app may answer 404 for a few seconds.

With the initial configuration, only the machine running the app can reach it. For a server, also set
`GARAGE_BIND_ADDRESS=0.0.0.0` and follow the [installation guide](docs/INSTALLAZIONE.md), which covers
host names, checks, updates and backups.

<p align="left">
  <img src="docs/img/homepage.png" width="1000" alt="Job Tracker home page, in Italian: number of projects by status, two featured projects with completed objectives, and the general notes board">
</p>

## What you can do with it

- **Projects and objectives**: status, priority, due dates and percentage of objectives done. Projects
  with no activity for more than 21 days are highlighted.
- **Alerts**: objectives overdue or due within 3 days, AI proposals, stalled projects.
- **Notes**: one board per project and a general one, from which you can move a note into a project.
- **Documents**: Markdown pages written in the app, links and uploaded files, such as PDFs.
- **History**: who changed what and when, you or a specific AI, with before and after.

## AI assistants

Each AI has its own token, which you can revoke. You choose a level for each action, and the app
enforces it. With the initial permissions:

| You ask the assistant to | Level | What happens |
|---|---|---|
| check off an objective, add a note | **Allowed** (*Consentita*) | the change is immediate |
| create an objective, change a project's priority, upload a file | **On approval** (*Su approvazione*) | you get a proposal and decide |
| delete a project | **Forbidden** (*Vietata*) | it can't: the MCP server has no tool for it |

Reading is always allowed.

### Connect Claude Code

In **Impostazioni** (Settings), under **Client AI**, create a client and copy its token. In a terminal,
run this line by itself and paste the token (nothing shows while you paste):

```bash
printf 'Token: '; read -rs TOKEN; echo
```

Then, in the same terminal:

```bash
claude mcp add --transport http --scope user jobtracker http://localhost/mcp --header "Authorization: Bearer $TOKEN"
unset TOKEN
```

Open a new session and ask: *"List my projects on Job Tracker"*. Permissions, other assistants and
common problems are in the [MCP guide](docs/MCP.md).

## Architecture

Every external request goes through Traefik, which routes it to the right service. Only the core writes
to the database and enforces AI permissions: the MCP server forwards requests to it with the
assistant's token. Files travel directly between the browser and Garage, through signed links that
expire.

| Service | Technology | Role |
|---|---|---|
| **traefik** | Traefik v3 | single entry point |
| **frontend** | Svelte 5, SvelteKit, nginx | web interface |
| **core** | Java 25, Spring Boot 4, Spring Modulith | API, permissions, proposals, history |
| **document-service** | Java 25, Spring Boot 4 | signed links for files, internal only |
| **mcp** | Python 3.15, MCP SDK | access for AI assistants |
| **core-db** | PostgreSQL 17 | all data except files |
| **garage** | Garage v2, S3-compatible | uploaded files |

The diagram and the principles behind the code are in [Architecture](docs/ARCHITETTURA.md).

## Limitations

- HTTP only: passwords and tokens travel unencrypted, so use the app on your own PC or on a network
  you trust.
- One user per installation.
- Permissions apply to all connected AIs, not to each one.
- The MCP connection has been tested only with Claude Code.
- The interface is in Italian only.

## Documentation

The guides are in Italian.

| Guide | Contents |
|---|---|
| [Installation](docs/INSTALLAZIONE.md) | configuration, server, updates, backup |
| [MCP](docs/MCP.md) | tokens, permissions, connecting an assistant, common problems |
| [Architecture](docs/ARCHITETTURA.md) | diagram, services, code principles |
| [API](docs/API.md) | core endpoints and MCP tools |
| [Traefik](docs/TRAEFIK.md) | gateway routes and configuration |
| [Garage](docs/GARAGE.md) | file storage |
| [Frontend](docs/FRONTEND.md) | interface commands and structure |

## Roadmap

- HTTPS and sign-in with Keycloak and oauth2-proxy
- Centralized logs with Alloy, Loki and Grafana
- Separate permissions for each AI
- Notifications and reminders
- Importing a project from a Markdown file
- Turning a note into an objective with one click
- A separate section for topics to study
- Multiple users and project sharing
- Deployment on Kubernetes

## Support

If Job Tracker is useful to you, star the [GitHub repository](https://github.com/GiulioCornelli/JobTracker).
To report a problem, open an [issue](https://github.com/GiulioCornelli/JobTracker/issues).

## License

Copyright © 2026 Giulio Cornelli.

[GNU Affero General Public License v3.0](LICENSE). Anyone who distributes a modified version, or makes
it available to others over a network, must make its source code available under the same license.
