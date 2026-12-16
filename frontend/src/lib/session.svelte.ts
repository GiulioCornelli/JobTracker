import { api } from '#lib/api/client.ts';
import { alertCount, loadAlerts } from '#lib/alerts.ts';
import type { Actor } from '#lib/api/types.ts';

/** Utente corrente (GET /api/auth/me); null finché non caricato o dopo l'uscita. */
export const session = $state<{ user: Actor | null; attention: number }>({ user: null, attention: 0 });

export async function loadSession(): Promise<Actor> {
	session.user = await api.get<Actor>('/api/auth/me');
	return session.user;
}

export async function logout(): Promise<void> {
	await api.send('POST', '/api/auth/logout');
	session.user = null;
}

/** Aggiorna il numero accanto ad "Avvisi"; un errore non deve rompere la navigazione. */
export async function refreshAttention(): Promise<void> {
	try {
		session.attention = alertCount(await loadAlerts(api));
	} catch {
		/* il numero resta quello di prima */
	}
}
