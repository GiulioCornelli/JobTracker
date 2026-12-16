import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, cleanup, fireEvent } from '@testing-library/svelte';

const get = vi.hoisted(() => vi.fn());
const send = vi.hoisted(() => vi.fn());
vi.mock('#lib/api/client.ts', () => {
	class ApiError extends Error {}
	class ConflictError extends ApiError {}
	return { api: { get, send }, ApiError, ConflictError };
});
import Page from './+page.svelte';

const prop = { id: 'pr1', projectId: null, action: 'NOTE_CREATE', status: 'PENDING', actor: { id: 'a', name: 'Claude', kind: 'AI' }, before: null, after: { text: 'Idea' }, createdAt: '2026-12-01T10:00:00Z' };
beforeEach(() => {
	get.mockReset().mockImplementation(async (p: string) =>
		p.startsWith('/api/proposals') ? [prop] : p.startsWith('/api/objectives') ? [] : []
	);
	send.mockReset().mockResolvedValue({ kind: 'done', data: undefined });
});
afterEach(cleanup);

describe('Avvisi', () => {
	it('una proposta su nota generale si approva da qui', async () => {
		render(Page);
		await fireEvent.click(await screen.findByRole('button', { name: 'Approva' }));
		expect(send).toHaveBeenCalledWith('POST', '/api/proposals/pr1/approve');
		expect(screen.getByRole('button', { name: 'Rifiuta' })).toBeTruthy();
	});
});
