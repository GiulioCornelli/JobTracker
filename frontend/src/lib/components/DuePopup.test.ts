import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, cleanup, fireEvent } from '@testing-library/svelte';

const get = vi.hoisted(() => vi.fn());
vi.mock('#lib/api/client.ts', () => ({ api: { get } }));
import DuePopup from './DuePopup.svelte';
import { localToday } from '#lib/dates.ts';

const item = { objectiveId: 'o1', title: 'Backup', priority: 'LOW', dueDate: localToday(), projectId: 'p1', projectName: 'Lab' };
beforeEach(() => {
	localStorage.clear();
	HTMLDialogElement.prototype.showModal ??= function (this: HTMLDialogElement) { this.setAttribute('open', ''); };
	HTMLDialogElement.prototype.close ??= function (this: HTMLDialogElement) { this.removeAttribute('open'); };
	get.mockReset().mockResolvedValue([item]);
});
afterEach(cleanup);

describe('DuePopup', () => {
	it('salva la data appena mostrato (anche senza chiudere) e non riappare lo stesso giorno', async () => {
		render(DuePopup);
		const link = await screen.findByRole('link', { name: /Backup/, hidden: true });
		expect(link.getAttribute('href')).toBe('/progetti/p1#obiettivo-o1');
		expect(localStorage.getItem('jt.duePopup.lastShown')).toBe(localToday());
		cleanup(); // navigazione: smontaggio senza close
		render(DuePopup);
		await vi.waitFor(() => expect(get).toHaveBeenCalledTimes(2));
		expect(screen.queryByRole('link', { name: /Backup/, hidden: true })).toBeNull();
	});
	it('il clic su una riga chiude il dialog (la shell resta montata)', async () => {
		const { container } = render(DuePopup);
		const link = await screen.findByRole('link', { name: /Backup/, hidden: true });
		const dlg = container.querySelector('dialog')!;
		expect(dlg.open).toBe(true);
		await fireEvent.click(link);
		expect(dlg.open).toBe(false);
	});
	it('non mostra nulla senza scadenze', async () => {
		get.mockResolvedValue([]);
		render(DuePopup);
		await vi.waitFor(() => expect(get).toHaveBeenCalled());
		expect(localStorage.getItem('jt.duePopup.lastShown')).toBeNull();
	});
});
