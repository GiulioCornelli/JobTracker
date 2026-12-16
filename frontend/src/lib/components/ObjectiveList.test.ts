import { afterEach, describe, expect, it, vi } from 'vitest';
import { render, screen, cleanup, fireEvent, within } from '@testing-library/svelte';

const send = vi.hoisted(() => vi.fn());
vi.mock('#lib/api/client.ts', async (orig) => ({ ...(await orig<object>()), api: { get: vi.fn(), send } }));
vi.mock('#lib/session.svelte.ts', () => ({ refreshAttention: vi.fn() }));

import ObjectiveList from './ObjectiveList.svelte';
import type { Objective } from '#lib/api/types.ts';

const actor = { id: 'u', name: 'Tu', kind: 'USER' as const };
const obj = (over: Partial<Objective> = {}): Objective => ({
	id: 'o1', projectId: 'p1', title: 'Configurare Traefik', description: '', priority: 'MEDIUM', done: false,
	dueDate: null, author: actor, createdAt: '2026-12-01T00:00:00Z', version: 1, ...over
});
// jsdom non implementa <dialog>.showModal
HTMLDialogElement.prototype.showModal ??= function (this: HTMLDialogElement) { this.open = true; };
afterEach(() => { cleanup(); send.mockReset(); });

describe('ObjectiveList', () => {
	it('spunta con risposta done: l\'obiettivo passa tra i fatti', async () => {
		send.mockResolvedValue({ kind: 'done', data: obj({ done: true, version: 2 }) });
		render(ObjectiveList, { projectId: 'p1', objectives: [obj()], today: '2026-12-16' });
		await fireEvent.click(screen.getByRole('checkbox', { name: /Configurare Traefik/ }));
		expect(send).toHaveBeenCalledWith('PUT', '/api/projects/p1/objectives/o1/done', { version: 1, done: true });
		await fireEvent.click(await screen.findByRole('button', { name: /1 fatti/ }));
		const fatti = await screen.findByRole('region', { name: 'Fatti' });
		expect(within(fatti).getByText('Configurare Traefik')).toBeTruthy();
	});

	it('spunta con risposta proposed: non sposta e mostra la proposta', async () => {
		send.mockResolvedValue({ kind: 'proposed', proposalId: 'x' });
		render(ObjectiveList, { projectId: 'p1', objectives: [obj()], today: '2026-12-16' });
		await fireEvent.click(screen.getByRole('checkbox', { name: /Configurare Traefik/ }));
		expect(await screen.findByText(/Proposta inviata/)).toBeTruthy();
		expect(screen.queryByRole('region', { name: 'Fatti' })).toBeNull();
		expect((screen.getByRole('checkbox', { name: /Configurare Traefik/ }) as HTMLInputElement).checked).toBe(false);
	});

	it('elimina con conferma: DELETE con version e obiettivo rimosso', async () => {
		send.mockResolvedValue({ kind: 'done', data: undefined });
		render(ObjectiveList, { projectId: 'p1', objectives: [obj()], today: '2026-12-16' });
		await fireEvent.click(screen.getByRole('button', { name: /Elimina Configurare/ }));
		await fireEvent.click(await screen.findByRole('button', { name: 'Elimina' }));
		expect(send).toHaveBeenCalledWith('DELETE', '/api/projects/p1/objectives/o1?version=1');
		await vi.waitFor(() => expect(screen.queryByText('Configurare Traefik')).toBeNull());
	});

	it('elimina con risposta proposed: l\'obiettivo resta e compare l\'avviso', async () => {
		send.mockResolvedValue({ kind: 'proposed', proposalId: 'x' });
		render(ObjectiveList, { projectId: 'p1', objectives: [obj()], today: '2026-12-16' });
		await fireEvent.click(screen.getByRole('button', { name: /Elimina Configurare/ }));
		await fireEvent.click(await screen.findByRole('button', { name: 'Elimina' }));
		expect(await screen.findByText(/Proposta inviata/)).toBeTruthy();
		expect(screen.getByText('Configurare Traefik')).toBeTruthy();
	});
});
