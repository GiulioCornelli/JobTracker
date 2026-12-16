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

const note = { id: 'n1', projectId: null, text: 'Idea', author: { id: 'u', name: 'Io', kind: 'USER' }, createdAt: '2026-12-01T10:00:00Z', version: 3 };
beforeEach(() => {
	HTMLDialogElement.prototype.showModal ??= function (this: HTMLDialogElement) { this.setAttribute('open', ''); };
	HTMLDialogElement.prototype.close ??= function (this: HTMLDialogElement) { this.removeAttribute('open'); };
	get.mockReset().mockImplementation(async (p: string) => (p === '/api/notes' ? [note] : [{ id: 'p1', name: 'Lab' }]));
	send.mockReset();
});
afterEach(cleanup);

describe('Note generali', () => {
	it('sposta una nota in un progetto con PUT e la toglie dall\'elenco', async () => {
		send.mockResolvedValue({ kind: 'done', data: { ...note, projectId: 'p1' } });
		render(Page);
		await fireEvent.click(await screen.findByRole('button', { name: 'Sposta in un progetto' }));
		await fireEvent.change(screen.getByLabelText('Progetto'), { target: { value: 'p1' } });
		await fireEvent.click(screen.getByRole('button', { name: 'Sposta' }));
		expect(send).toHaveBeenCalledWith('PUT', '/api/notes/n1/project', { version: 3, projectId: 'p1' });
		await vi.waitFor(() => expect(screen.queryByText('Idea')).toBeNull());
	});
	it('una 202 non toglie la nota e mostra "proposta inviata"', async () => {
		send.mockResolvedValue({ kind: 'proposed', proposalId: 'x' });
		render(Page);
		await fireEvent.click(await screen.findByRole('button', { name: 'Sposta in un progetto' }));
		await fireEvent.change(screen.getByLabelText('Progetto'), { target: { value: 'p1' } });
		await fireEvent.click(screen.getByRole('button', { name: 'Sposta' }));
		expect(await screen.findByText(/Proposta inviata/)).toBeTruthy();
		expect(screen.getByText('Idea')).toBeTruthy();
	});
});
