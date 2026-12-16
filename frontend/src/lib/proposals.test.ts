import { describe, expect, it } from 'vitest';
import type { Proposal } from '#lib/api/types.ts';
import { describeProposal, proposalSubject } from '#lib/proposals.ts';

const base: Proposal = {
	id: 'p1', actor: { id: 'a', name: 'Claude', kind: 'AI' } as Proposal['actor'], action: 'PROJECT_EDIT',
	projectId: 'x', targetType: 'PROJECT', targetId: 'x', before: null, after: null, status: 'PENDING', createdAt: '2026-12-16T10:00:00Z'
};

describe('describeProposal', () => {
	it('modifica: solo i campi cambiati, con prima/dopo', () => {
		const d = describeProposal({
			...base,
			before: { name: 'A', priority: 'MEDIUM', description: 'old' },
			after: { name: 'A', priority: 'HIGH', description: 'new' }
		});
		expect(d.kind).toBe('edit');
		expect(d.title).toBe('Modifica del progetto');
		expect(d.fields).toEqual([
			{ label: 'Priorità', before: 'media', after: 'alta' },
			{ label: 'Descrizione', before: 'old', after: 'new' }
		]);
	});
	it('campi null in after = non toccati; dueDate "" = scadenza rimossa', () => {
		const d = describeProposal({
			...base,
			before: { name: 'A', description: 'd', priority: 'MEDIUM', dueDate: '2026-12-20' },
			after: { name: null, description: null, status: null, priority: 'HIGH', dueDate: '' }
		});
		expect(d.fields).toEqual([
			{ label: 'Priorità', before: 'media', after: 'alta' },
			{ label: 'Scadenza', before: '2026-12-20', after: '—' }
		]);
	});
	it('creazione', () => {
		const d = describeProposal({ ...base, action: 'OBJECTIVE_CREATE', after: { title: 'T' } });
		expect(d.kind).toBe('create');
		expect(d.title).toBe('Nuovo obiettivo');
	});
	it('cancellazione', () => {
		expect(describeProposal({ ...base, action: 'OBJECTIVE_DELETE' }).kind).toBe('delete');
	});
	it('azione sconosciuta: titolo generico', () => {
		const d = describeProposal({ ...base, action: 'BOH' as never });
		expect(d.title).toBe('Proposta');
	});
});

describe('proposalSubject', () => {
	it('titolo dell\'obiettivo per le modifiche, nome file per gli upload', () => {
		expect(proposalSubject({ ...base, action: 'OBJECTIVE_TOGGLE', before: { title: 'Obj' }, after: { done: true } })).toBe('Obj');
		expect(proposalSubject({ ...base, action: 'FILE_UPLOAD', after: { fileName: 'a.pdf', size: 1048576 } })).toBe('a.pdf (1.0 MB)');
	});
});
