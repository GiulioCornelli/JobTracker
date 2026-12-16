import { api } from './api/client';
import type { Actor } from './api/types';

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
