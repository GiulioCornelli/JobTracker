import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, cleanup, fireEvent } from '@testing-library/svelte';

const get = vi.hoisted(() => vi.fn());
const send = vi.hoisted(() => vi.fn());
vi.mock('#lib/api/client.ts', () => ({ api: { get, send }, ApiError: class extends Error {} }));
import AiClients from './AiClients.svelte';

const client = { id: 'c1', name: 'Claude', tokenExpiresAt: null, revoked: false };
beforeEach(() => {
	HTMLDialogElement.prototype.showModal ??= function (this: HTMLDialogElement) { this.setAttribute('open', ''); };
	HTMLDialogElement.prototype.close ??= function (this: HTMLDialogElement) { this.removeAttribute('open'); };
	get.mockReset().mockResolvedValue([]);
	send.mockReset();
});
afterEach(cleanup);

describe('AiClients', () => {
	it('il token appena creato è visibile una volta e sparisce al ricaricamento dell\'elenco', async () => {
		send.mockResolvedValueOnce({ kind: 'done', data: { id: 'c1', name: 'Claude', token: 'SECRET-123', expiresAt: '2027-01-01T00:00:00Z' } });
		render(AiClients);
		await fireEvent.input(await screen.findByLabelText('Nome del client'), { target: { value: 'Claude' } });
		await fireEvent.click(screen.getByRole('button', { name: 'Crea client' }));
		expect(await screen.findByText('SECRET-123')).toBeTruthy();
		expect(screen.getByText(/non verrà più mostrato/i)).toBeTruthy();
		expect(send).toHaveBeenCalledWith('POST', '/api/ai-clients', { name: 'Claude' });
		get.mockResolvedValue([client]);
		cleanup();
		render(AiClients);
		await screen.findByText('Claude');
		expect(screen.queryByText('SECRET-123')).toBeNull();
	});
	it('rigenera mostra il nuovo token; revoca chiede conferma', async () => {
		get.mockResolvedValue([client]);
		send.mockResolvedValueOnce({ kind: 'done', data: { id: 'c1', name: 'Claude', token: 'NEW-TOK', expiresAt: '2027-01-01T00:00:00Z' } });
		render(AiClients);
		await fireEvent.click(await screen.findByRole('button', { name: 'Rigenera' }));
		expect(send).toHaveBeenCalledWith('POST', '/api/ai-clients/c1/token');
		expect(await screen.findByText('NEW-TOK')).toBeTruthy();
		send.mockResolvedValueOnce({ kind: 'done', data: undefined });
		await fireEvent.click(screen.getByRole('button', { name: 'Revoca' }));
		expect(send).toHaveBeenCalledTimes(1); // serve la conferma
		await fireEvent.click(screen.getAllByRole('button', { name: 'Revoca', hidden: true }).at(-1)!); // conferma nel dialog
		await vi.waitFor(() => expect(send).toHaveBeenCalledWith('DELETE', '/api/ai-clients/c1/token'));
	});
});
