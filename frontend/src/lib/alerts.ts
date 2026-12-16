import type { DueObjective, Proposal, ProjectSummary, Uuid } from './api/types.ts';

export type Alerts = {
	scadenze: DueObjective[];
	perProgetto: { projectId: Uuid; proposals: Proposal[] }[];
	progettiProposti: Proposal[];
	noteGenerali: Proposal[];
	fermi: ProjectSummary[];
};

export function buildAlerts(due: DueObjective[], proposals: Proposal[], summaries: ProjectSummary[]): Alerts {
	const pending = proposals.filter((p) => p.status === 'PENDING');
	const byProject = new Map<Uuid, Proposal[]>();
	for (const p of pending) {
		if (p.projectId && p.action !== 'PROJECT_CREATE') {
			byProject.set(p.projectId, [...(byProject.get(p.projectId) ?? []), p]);
		}
	}
	return {
		scadenze: due,
		perProgetto: [...byProject].map(([projectId, proposals]) => ({ projectId, proposals })),
		progettiProposti: pending.filter((p) => p.action === 'PROJECT_CREATE'),
		noteGenerali: pending.filter((p) => !p.projectId && p.action.startsWith('NOTE_')),
		fermi: summaries.filter((s) => s.stale)
	};
}

/** Numero nel menu: tutto tranne i progetti fermi. */
export const alertCount = (a: Alerts): number =>
	a.scadenze.length +
	a.perProgetto.reduce((n, g) => n + g.proposals.length, 0) +
	a.progettiProposti.length +
	a.noteGenerali.length;

/** Carica i dati degli avvisi dal core. */
export async function loadAlerts(api: { get<T>(p: string): Promise<T> }): Promise<Alerts> {
	const [due, proposals, summaries] = await Promise.all([
		api.get<DueObjective[]>('/api/objectives/due?withinDays=3'),
		api.get<Proposal[]>('/api/proposals?status=PENDING'),
		api.get<ProjectSummary[]>('/api/projects')
	]);
	return buildAlerts(due, proposals, summaries);
}
