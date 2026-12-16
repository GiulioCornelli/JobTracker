import type { Priority, ProjectStatus, ProjectSummary } from './api/types.ts';

export const STATUS_LABEL: Record<ProjectStatus, string> = {
	IDEA: 'Da progettare', IN_PROGRESS: 'In sviluppo', PAUSED: 'In pausa', DONE: 'Completato'
};
export const PRIORITY_LABEL: Record<Priority, string> = { HIGH: 'alta', MEDIUM: 'media', LOW: 'bassa' };
export const PRIORITY_RANK: Record<Priority, number> = { HIGH: 0, MEDIUM: 1, LOW: 2 };

export function countByStatus(s: ProjectSummary[]): Record<ProjectStatus, number> {
	const r: Record<ProjectStatus, number> = { IDEA: 0, IN_PROGRESS: 0, PAUSED: 0, DONE: 0 };
	for (const p of s) r[p.status]++;
	return r;
}

/** Fino a 3 progetti non completati: con scadenza (più vicina prima), poi priorità, poi ultima attività. */
export function pickFeatured(s: ProjectSummary[]): ProjectSummary[] {
	return s
		.filter((p) => p.status !== 'DONE')
		.sort(
			(a, b) =>
				Number(!a.dueDate) - Number(!b.dueDate) ||
				(a.dueDate && b.dueDate ? a.dueDate.localeCompare(b.dueDate) : 0) ||
				PRIORITY_RANK[a.priority] - PRIORITY_RANK[b.priority] ||
				b.lastActivityAt.localeCompare(a.lastActivityAt)
		)
		.slice(0, 3);
}
