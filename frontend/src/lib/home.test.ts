import { describe, expect, it } from 'vitest';
import { countByStatus, pickFeatured } from './home.ts';
import type { ProjectSummary } from './api/types.ts';

let n = 0;
const p = (o: Partial<ProjectSummary>): ProjectSummary => ({
	id: `p${++n}`, name: `P${n}`, status: 'IN_PROGRESS', priority: 'MEDIUM', doneObjectives: 0, totalObjectives: 0,
	percentDone: 0, lastActivityAt: '2026-12-01T00:00:00Z', stale: false, dueDate: null, ...o
});

describe('countByStatus', () => {
	it('conta per stato, anche zero', () => {
		expect(countByStatus([p({ status: 'IDEA' }), p({}), p({}), p({ status: 'DONE' })])).toEqual({
			IDEA: 1, IN_PROGRESS: 2, PAUSED: 0, DONE: 1
		});
	});
});
describe('pickFeatured', () => {
	it('esclude DONE anche con scadenza vicina', () => {
		const done = p({ status: 'DONE', dueDate: '2026-12-17' });
		expect(pickFeatured([done])).toEqual([]);
	});
	it('scadenza prima di priorità alta senza scadenza', () => {
		const high = p({ priority: 'HIGH' });
		const due = p({ priority: 'LOW', dueDate: '2026-12-30' });
		expect(pickFeatured([high, due])[0]).toBe(due);
	});
	it('scadenza più vicina prima; poi priorità; poi ultima attività; max 3', () => {
		const a = p({ dueDate: '2026-12-20' });
		const b = p({ dueDate: '2026-12-18' });
		const c = p({ priority: 'LOW', lastActivityAt: '2026-12-10T00:00:00Z' });
		const d = p({ priority: 'HIGH', lastActivityAt: '2026-12-02T00:00:00Z' });
		const e = p({ priority: 'HIGH', lastActivityAt: '2026-12-09T00:00:00Z' });
		const r = pickFeatured([c, d, e, a, b]);
		expect(r).toEqual([b, a, e]);
	});
});
