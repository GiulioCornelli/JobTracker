import { afterEach, describe, expect, it, vi } from 'vitest';
import { render, screen, cleanup, fireEvent } from '@testing-library/svelte';

const goto = vi.hoisted(() => vi.fn());
vi.mock('$app/state', () => ({ page: { url: new URL('http://localhost/login?next=%2F80') } }));
vi.mock('$app/navigation', () => ({ goto }));
vi.mock('#lib/api/client.ts', async (orig) => ({ ...(await orig<object>()), api: { get: vi.fn(), send: vi.fn() } }));
vi.mock('#lib/session.svelte.ts', () => ({ loadSession: vi.fn() }));

import Page from './+page.svelte';

afterEach(cleanup);

describe('login', () => {
	it('va alla home se la destinazione next non è una rotta', async () => {
		goto.mockRejectedValueOnce(new Error('navigation_route_missing'));
		const { container } = render(Page);
		await fireEvent.submit(container.querySelector('form')!);
		await vi.waitFor(() => expect(goto).toHaveBeenLastCalledWith('/'));
		expect(goto).toHaveBeenNthCalledWith(1, '/80');
		expect(screen.queryByRole('alert')).toBeNull();
	});
});
