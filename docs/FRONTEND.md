# Frontend

[← Torna al README](../README.md)

Comandi e percorsi sono relativi alla cartella `frontend/`.

SvelteKit 3 (Svelte 5, rune) in modalità SPA (`adapter-static`, `ssr = false`), TypeScript, CSS proprio
con variabili (`src/app.css`). Specifica: `../../docs/superpowers/specs/2026-12-16-frontend-design.md`.

## Comandi

```bash
npm install
npm run dev      # http://localhost:5173, /api in proxy verso http://localhost (Traefik: stack avviato)
npm run check    # svelte-check
npm run test     # vitest
npm run build    # output statico in build/
```

## Struttura

- `src/lib/api/client.ts`: unico client HTTP (CSRF, 401 → login, 409 → `ConflictError`, 202 → `proposed`).
- `src/lib/api/types.ts`: tipi delle risposte del core.
- `src/lib/theme.svelte.ts`: tema (default scuro, `localStorage['jt.theme']`); `static/theme-init.js` lo applica prima del primo disegno.
- `src/lib/session.svelte.ts`: utente corrente, conteggio avvisi (`refreshAttention`), logout.
- `src/lib/components/AppShell.svelte`: menu laterale (≥ 900 px) / barra in basso.
- `src/routes/`: una cartella per rotta.
- `Dockerfile`, `nginx/default.conf.template`: nginx con fallback SPA e CSP (l'hash dello script di avvio si legge da `index.html` in fase di build).
