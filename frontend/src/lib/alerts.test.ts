import { describe, expect, it } from 'vitest';
import { buildAlerts, alertCount } from './alerts.ts';
import type { DueObjective, Proposal, ProjectSummary } from './api/types.ts';

const actor = { id: 'a', name: 'Claude', kind: 'AI' as const };
const prop = (o: Partial<Proposal>): Proposal => ({
	id: crypto.randomUUID(), actor, action: 'OBJECTIVE_CREATE', projectId: 'p1', targetType: null, targetId: null,
	before: null, after: null, status: 'PENDING', createdAt: '2026-12-16T00:00:00Z', ...o
});
const sum = (o: Partial<ProjectSummary>): ProjectSummary => ({
	id: 'p1', name: 'P', status: 'IN_PROGRESS', priority: 'LOW', doneObjectives: 0, totalObjectives: 0, percentDone: 0,
	lastActivityAt: '2026-12-01T00:00:00Z', stale: false, dueDate: null, ...o
});
const due: DueObjective = { objectiveId: 'o', title: 't', priority: 'LOW', dueDate: '2026-12-16', projectId: 'p1', projectName: 'P' };

describe('buildAlerts', () => {
	const g = buildAlerts(
		[due],
		[
			prop({}), prop({ action: 'DOCUMENT_CREATE' }), prop({ projectId: 'p2' }),
			prop({ action: 'PROJECT_CREATE', projectId: null }),
			prop({ action: 'NOTE_CREATE', projectId: null }), prop({ action: 'NOTE_EDIT', projectId: null })
		],
		[sum({}), sum({ id: 'p2', stale: true })]
	);
	it('divide in gruppi', () => {
		expect(g.scadenze).toEqual([due]);
		expect(g.perProgetto.map((x) => [x.projectId, x.proposals.length])).toEqual([['p1', 2], ['p2', 1]]);
		expect(g.progettiProposti).toHaveLength(1);
		expect(g.noteGenerali).toHaveLength(2);
		expect(g.fermi.map((s) => s.id)).toEqual(['p2']);
	});
	it('alertCount non conta i fermi', () => {
		expect(alertCount(g)).toBe(1 + 3 + 1 + 2);
	});
	it('ignora proposte non PENDING', () => {
		expect(buildAlerts([], [prop({ status: 'APPROVED' })], []).perProgetto).toEqual([]);
	});
});
