import { goto } from '$app/navigation';

export class ApiError extends Error {
	constructor(
		public status: number,
		public title: string,
		public detail?: string
	) {
		super(detail ? `${title}: ${detail}` : title);
	}
}
/** 409: la versione letta non è più quella corrente (un'AI o un'altra scheda ha modificato). */
export class ConflictError extends ApiError {}

/** `proposed` = 202: l'AI ha solo proposto, la modifica NON è stata eseguita. */
export type Mutation<T> = { kind: 'done'; data: T } | { kind: 'proposed'; proposalId: string };

const WRITE = new Set(['POST', 'PUT', 'PATCH', 'DELETE']);

function xsrfToken(): string | undefined {
	const m = document.cookie.match(/(?:^|;\s*)XSRF-TOKEN=([^;]*)/);
	return m ? decodeURIComponent(m[1]) : undefined;
}

// Solo l'API del core: l'header CSRF non deve mai finire su un'altra origine. Per gli URL firmati (Garage) usare fetch diretto.
async function request(method: string, path: string, body?: unknown): Promise<Response> {
	if (!path.startsWith('/api/')) throw new Error(`Percorso non ammesso: ${path}`);
	const headers = new Headers({ Accept: 'application/json' });
	if (body !== undefined) headers.set('Content-Type', 'application/json');
	if (WRITE.has(method)) {
		const token = xsrfToken();
		if (token) headers.set('X-XSRF-TOKEN', token);
	}
	const res = await fetch(path, {
		method,
		headers,
		credentials: 'same-origin',
		body: body === undefined ? undefined : JSON.stringify(body)
	});
	if (res.ok) return res;

	let title = res.statusText || `Errore ${res.status}`;
	let detail: string | undefined;
	if ((res.headers.get('content-type') ?? '').includes('json')) {
		const p = await res.json().catch(() => null);
		if (p?.title) title = p.title;
		detail = p?.detail;
	}
	if (res.status === 401) {
		// il login stesso risponde 401 per credenziali errate: lì niente redirect
		if (!path.startsWith('/api/auth/login') && !location.pathname.startsWith('/login')) {
			await goto(`/login?next=${encodeURIComponent(location.pathname + location.search)}`);
		}
		throw new ApiError(401, title, detail);
	}
	throw new (res.status === 409 ? ConflictError : ApiError)(res.status, title, detail);
}

async function parse<T>(res: Response): Promise<T> {
	if (res.status === 204 || !(res.headers.get('content-type') ?? '').includes('json')) {
		return undefined as T;
	}
	return (await res.json()) as T;
}

export const api = {
	async get<T>(path: string): Promise<T> {
		return parse<T>(await request('GET', path));
	},
	async send<T>(
		method: 'POST' | 'PUT' | 'PATCH' | 'DELETE',
		path: string,
		body?: unknown
	): Promise<Mutation<T>> {
		const res = await request(method, path, body);
		if (res.status === 202) {
			const p = await res.json();
			return { kind: 'proposed', proposalId: p.proposalId };
		}
		return { kind: 'done', data: await parse<T>(res) };
	}
};
