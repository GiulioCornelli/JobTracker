import { beforeEach, describe, expect, it, vi } from 'vitest';

beforeEach(() => {
	localStorage.clear();
	delete document.documentElement.dataset.theme;
	vi.resetModules();
});

describe('theme', () => {
	it('default dark', async () => {
		const { theme } = await import('./theme.svelte');
		expect(theme.current).toBe('dark');
	});

	it('toggle passa a light e lo salva', async () => {
		const { theme } = await import('./theme.svelte');
		theme.toggle();
		expect(theme.current).toBe('light');
		expect(localStorage.getItem('jt.theme')).toBe('light');
		expect(document.documentElement.dataset.theme).toBe('light');
		theme.toggle();
		expect(localStorage.getItem('jt.theme')).toBe('dark');
	});

	it('legge il tema salvato', async () => {
		localStorage.setItem('jt.theme', 'light');
		const { theme } = await import('./theme.svelte');
		expect(theme.current).toBe('light');
	});
});
