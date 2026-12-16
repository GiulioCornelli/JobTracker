import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

const send = vi.hoisted(() => vi.fn());
vi.mock('#lib/api/client.ts', async (orig) => ({ ...(await orig<object>()), api: { get: vi.fn(), send } }));

import { uploadFile } from './upload.ts';

const calls: string[] = [];
let putStatus = 200;
let putHeaders: Record<string, string> = {};
class FakeXHR {
	status = 0;
	upload: { onprogress: ((e: unknown) => void) | null } = { onprogress: null };
	onload: (() => void) | null = null;
	onerror: (() => void) | null = null;
	private h: Record<string, string> = {};
	open(m: string, url: string) { calls.push(`PUT ${m} ${url}`); }
	setRequestHeader(k: string, v: string) { this.h[k] = v; }
	send() {
		putHeaders = this.h;
		this.status = putStatus;
		this.upload.onprogress?.({ lengthComputable: true, loaded: 5, total: 10 });
		this.onload?.();
	}
}

beforeEach(() => {
	calls.length = 0;
	putStatus = 200;
	vi.stubGlobal('XMLHttpRequest', FakeXHR);
	send.mockImplementation(async (_m: string, path: string) => {
		calls.push(`API ${path}`);
		if (path.endsWith('/files'))
			return { kind: 'done', data: { documentId: 'd1', uploadUrl: 'https://garage/x', headers: { 'x-sig': 's', 'content-type': 'text/plain' }, expiresInSeconds: 60 } };
		return { kind: 'done', data: { id: 'd1' } };
	});
});
afterEach(() => { vi.unstubAllGlobals(); send.mockReset(); });

const file = (name = 'a.txt', type = 'text/plain') => new File(['hello'], name, { type });

describe('uploadFile', () => {
	it('chiama richiesta, PUT firmato e conferma, in ordine', async () => {
		const progress = vi.fn();
		const r = await uploadFile('p1', file(), progress);
		expect(calls).toEqual(['API /api/projects/p1/files', 'PUT PUT https://garage/x', 'API /api/projects/p1/files/d1/confirm']);
		expect(send).toHaveBeenNthCalledWith(1, 'POST', '/api/projects/p1/files', { fileName: 'a.txt', size: 5, contentType: 'text/plain' });
		expect(putHeaders).toEqual({ 'x-sig': 's', 'content-type': 'text/plain' });
		expect(progress).toHaveBeenCalledWith(0.5);
		expect(r).toEqual({ kind: 'done', data: { id: 'd1' } });
	});
	it('non imposta gli header vietati dal browser', async () => {
		send.mockResolvedValueOnce({ kind: 'done', data: { documentId: 'd1', uploadUrl: 'https://garage/x', headers: { 'Content-Length': '12', Host: 'g', 'x-amz-meta-x': 'y' }, expiresInSeconds: 60 } });
		await uploadFile('p1', file());
		expect(putHeaders).toEqual({ 'x-amz-meta-x': 'y' });
	});
	it('non conferma se il PUT fallisce', async () => {
		putStatus = 403;
		await expect(uploadFile('p1', file())).rejects.toThrow();
		expect(calls.some((c) => c.includes('confirm'))).toBe(false);
	});
	it('una 202 sulla richiesta si propaga e non carica nulla', async () => {
		send.mockResolvedValueOnce({ kind: 'proposed', proposalId: 'x' });
		expect(await uploadFile('p1', file())).toEqual({ kind: 'proposed', proposalId: 'x' });
		expect(calls).toEqual([]);
	});
	it('nome di 201 caratteri: errore senza chiamate', async () => {
		await expect(uploadFile('p1', file('a'.repeat(201)))).rejects.toThrow(/200/);
		expect(send).not.toHaveBeenCalled();
	});
	it('file vuoto: errore senza chiamate', async () => {
		await expect(uploadFile('p1', new File([], 'v.txt'))).rejects.toThrow(/vuoto/);
		expect(send).not.toHaveBeenCalled();
	});
	it('file troppo grande: errore senza chiamate', async () => {
		const big = file();
		Object.defineProperty(big, 'size', { value: 5_368_709_121 });
		await expect(uploadFile('p1', big)).rejects.toThrow(/5 GiB/);
		expect(send).not.toHaveBeenCalled();
	});
});
