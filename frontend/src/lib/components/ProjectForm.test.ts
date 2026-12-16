import { afterEach, describe, expect, it, vi } from 'vitest';
import { render, screen, cleanup, fireEvent } from '@testing-library/svelte';

const send = vi.hoisted(() => vi.fn());
vi.mock('#lib/api/client.ts', async (orig) => ({ ...(await orig<object>()), api: { get: vi.fn(), send } }));

import ProjectForm from './ProjectForm.svelte';
import { ConflictError } from '#lib/api/client.ts';
import type { Project } from '#lib/api/types.ts';

const actor = { id: 'u', name: 'Tu', kind: 'USER' as const };
const project: Project = {
	id: 'p1', name: 'Job Tracker', description: 'd', status: 'IN_PROGRESS', priority: 'HIGH', dueDate: null,
	owner: actor, createdBy: actor, createdAt: '2026-12-01T00:00:00Z', version: 3
};
afterEach(() => { cleanup(); send.mockReset(); });

describe('ProjectForm', () => {
	it('nome vuoto: "Crea progetto" disattivato', async () => {
		render(ProjectForm, { ondone: vi.fn() });
		const btn = screen.getByRole('button', { name: 'Crea progetto' }) as HTMLButtonElement;
		expect(btn.disabled).toBe(true);
		await fireEvent.input(screen.getByLabelText('Nome'), { target: { value: 'Nuovo' } });
		expect(btn.disabled).toBe(false);
	});

	it('409: mostra il banner e conserva i valori dell\'utente', async () => {
		send.mockRejectedValue(new ConflictError(409, 'Conflitto'));
		render(ProjectForm, { project, ondone: vi.fn(), onreload: vi.fn() });
		await fireEvent.input(screen.getByLabelText('Nome'), { target: { value: 'Mio nome' } });
		await fireEvent.click(screen.getByRole('button', { name: 'Salva modifiche' }));
		expect(await screen.findByRole('button', { name: /Ricarica/ })).toBeTruthy();
		expect((screen.getByLabelText('Nome') as HTMLInputElement).value).toBe('Mio nome');
	});
});
