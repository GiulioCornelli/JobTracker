import { afterEach, describe, expect, it, vi } from 'vitest';
import { render, screen, cleanup } from '@testing-library/svelte';

const h = vi.hoisted(() => ({ id: 'a', notify: () => {}, get: vi.fn() }));
vi.mock('$app/state', async () => {
	const { createSubscriber } = await import('svelte/reactivity');
	const sub = createSubscriber((update) => {
		h.notify = update;
		return () => {};
	});
	return {
		page: {
			get params() { sub(); return { id: h.id }; },
			get url() { sub(); return new URL('http://localhost/progetti/' + h.id); }
		}
	};
});
vi.mock('#lib/api/client.ts', async (orig) => ({ ...(await orig<object>()), api: { get: h.get, send: vi.fn() } }));
vi.mock('#lib/session.svelte.ts', () => ({ refreshAttention: vi.fn() }));

import Page from './+page.svelte';

const actor = { id: 'u', name: 'Tu', kind: 'USER' };
h.get.mockImplementation(async (path: string) => {
	const id = path.split('/')[3];
	if (path === `/api/projects/${id}`) return { id, name: `Progetto ${id}`, description: '', status: 'IDEA', priority: 'LOW', dueDate: null, owner: actor, createdBy: actor, createdAt: '', version: 1 };
	return [];
});
afterEach(() => cleanup());

describe('pagina progetto', () => {
	it('ricarica i dati quando cambia il parametro id', async () => {
		render(Page);
		expect(await screen.findByRole('heading', { name: 'Progetto a' })).toBeTruthy();
		h.id = 'b';
		h.notify();
		expect(await screen.findByRole('heading', { name: 'Progetto b' })).toBeTruthy();
		expect(screen.queryByRole('heading', { name: 'Progetto a' })).toBeNull();
	});
});
