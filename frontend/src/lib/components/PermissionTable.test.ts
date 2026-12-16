import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, cleanup, fireEvent } from '@testing-library/svelte';

const get = vi.hoisted(() => vi.fn());
const send = vi.hoisted(() => vi.fn());
vi.mock('#lib/api/client.ts', () => ({ api: { get, send }, ApiError: class extends Error {} }));
import PermissionTable from './PermissionTable.svelte';

beforeEach(() => {
	get.mockReset().mockResolvedValue([{ action: 'NOTE_CREATE', level: 'ON_APPROVAL' }]);
	send.mockReset().mockResolvedValue({ kind: 'done', data: { action: 'NOTE_CREATE', level: 'ALLOWED' } });
});
afterEach(cleanup);

describe('PermissionTable', () => {
	it('mostra l\'etichetta italiana e cambiando livello chiama PUT col valore giusto', async () => {
		render(PermissionTable);
		const sel = (await screen.findByLabelText('Nuova nota')) as HTMLSelectElement;
		expect(sel.value).toBe('ON_APPROVAL');
		await fireEvent.change(sel, { target: { value: 'ALLOWED' } });
		expect(send).toHaveBeenCalledWith('PUT', '/api/permissions/NOTE_CREATE', { level: 'ALLOWED' });
		await vi.waitFor(() => expect(sel.value).toBe('ALLOWED'));
	});
});
