import { afterEach, describe, expect, it, vi } from 'vitest';
import { render, screen, cleanup, fireEvent } from '@testing-library/svelte';

import { createRawSnippet } from 'svelte';

const get = vi.hoisted(() => vi.fn());
vi.mock('$app/state', () => ({ page: { url: new URL('http://localhost/progetti') } }));
vi.mock('$app/navigation', () => ({ goto: vi.fn() }));
vi.mock('#lib/api/client.ts', async (orig) => ({ ...(await orig<object>()), api: { get, send: vi.fn() } }));

import Layout from './+layout.svelte';
import { session } from '#lib/session.svelte.ts';

const children = createRawSnippet(() => ({ render: () => '<p>contenuto</p>' }));
afterEach(() => { cleanup(); session.user = null; get.mockReset(); });

describe('layout', () => {
	it('con /me in errore (non 401) mostra messaggio e Riprova, che ricarica la sessione', async () => {
		get.mockRejectedValueOnce(new Error('rete')).mockResolvedValueOnce({ id: '1', name: 'u', kind: 'USER' });
		render(Layout, { children });
		expect(await screen.findByText('Servizio non raggiungibile')).toBeTruthy();
		await fireEvent.click(screen.getByRole('button', { name: 'Riprova' }));
		expect(await screen.findByText('contenuto')).toBeTruthy();
		expect(get.mock.calls.filter(([p]) => p === '/api/auth/me')).toHaveLength(2);
	});
});
