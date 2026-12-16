import { beforeEach, describe, expect, it, vi } from 'vitest';

const goto = vi.hoisted(() => vi.fn());
vi.mock('$app/navigation', () => ({ goto }));

import { api, ApiError, ConflictError } from './client';

const fetchMock = vi.fn();

function reply(status: number, body?: unknown, type = 'application/json') {
	fetchMock.mockResolvedValueOnce(
		new Response(body === undefined ? null : JSON.stringify(body), {
			status,
			headers: body === undefined ? {} : { 'content-type': type }
		})
	);
}
const sentHeaders = () => new Headers(fetchMock.mock.calls[0][1].headers);

beforeEach(() => {
	fetchMock.mockReset();
	goto.mockReset();
	vi.stubGlobal('fetch', fetchMock);
	document.cookie = 'XSRF-TOKEN=tok%3D123';
	history.pushState({}, '', '/progetti/abc');
});

describe('api client', () => {
	it('rifiuta percorsi fuori da /api/ senza chiamare fetch', async () => {
		await expect(api.send('POST', 'http://s3.localhost/x')).rejects.toThrow();
		await expect(api.get('//evil.com/api/x')).rejects.toThrow();
		expect(fetchMock).not.toHaveBeenCalled();
	});

	it('codifica next con i parametri di query', async () => {
		history.pushState({}, '', '/progetti?stato=a&ordine=b');
		reply(401);
		await api.get('/api/projects').catch(() => {});
		expect(goto).toHaveBeenCalledWith('/login?next=' + encodeURIComponent('/progetti?stato=a&ordine=b'));
	});

	it('su /login un 401 non rifà il redirect (next non diventa /login)', async () => {
		history.pushState({}, '', '/login?next=%2Fprogetti');
		reply(401);
		await api.get('/api/projects').catch(() => {});
		expect(goto).not.toHaveBeenCalled();
	});

	it('POST manda X-XSRF-TOKEN uguale al cookie, GET no', async () => {
		reply(200, { ok: 1 });
		await api.send('POST', '/api/projects', { name: 'x' });
		expect(sentHeaders().get('X-XSRF-TOKEN')).toBe('tok=123');
		expect(fetchMock.mock.calls[0][1].credentials).toBe('same-origin');

		fetchMock.mockClear();
		reply(200, []);
		await api.get('/api/projects');
		expect(sentHeaders().has('X-XSRF-TOKEN')).toBe(false);
	});

	it('202 con proposalId diventa proposed, mai done', async () => {
		reply(202, { proposalId: 'p1', status: 'PENDING' });
		expect(await api.send('PATCH', '/api/projects/1', {})).toEqual({ kind: 'proposed', proposalId: 'p1' });
	});

	it('200 diventa done con i dati; 204 done senza dati', async () => {
		reply(200, { id: 1 });
		expect(await api.send('PATCH', '/api/projects/1', {})).toEqual({ kind: 'done', data: { id: 1 } });
		reply(204);
		expect(await api.send('DELETE', '/api/projects/1')).toEqual({ kind: 'done', data: undefined });
	});

	it('409 lancia ConflictError', async () => {
		reply(409, { title: 'Conflitto' }, 'application/problem+json');
		const err = (await api.send('PATCH', '/api/projects/1', {}).catch((e) => e)) as ApiError;
		expect(err).toBeInstanceOf(ConflictError);
		expect(err.status).toBe(409);
	});

	it('401 va al login con next e lancia', async () => {
		reply(401);
		await expect(api.get('/api/projects')).rejects.toBeInstanceOf(ApiError);
		expect(goto).toHaveBeenCalledWith('/login?next=%2Fprogetti%2Fabc');
	});

	it('problem+json 400 diventa ApiError con title e detail', async () => {
		reply(400, { title: 'Richiesta non valida', detail: 'name vuoto' }, 'application/problem+json');
		const err = (await api.get('/api/projects').catch((e) => e)) as ApiError;
		expect(err).toBeInstanceOf(ApiError);
		expect(err).not.toBeInstanceOf(ConflictError);
		expect(err.status).toBe(400);
		expect(err.title).toBe('Richiesta non valida');
		expect(err.detail).toBe('name vuoto');
	});
});
