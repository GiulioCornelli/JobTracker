/** Destinazione dopo il login: solo percorsi interni, mai /login, mai "//host" o "/\host". */
export function safeNext(raw: string | null, origin: string): string {
	if (!raw || !raw.startsWith('/') || raw.startsWith('//') || raw.startsWith('/\\')) return '/';
	const u = new URL(raw, origin);
	if (u.origin !== origin || u.pathname.startsWith('/login')) return '/';
	return u.pathname + u.search + u.hash;
}
