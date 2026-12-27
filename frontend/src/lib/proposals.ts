import { api, ApiError, ConflictError } from '#lib/api/client.ts';
import type { Proposal } from '#lib/api/types.ts';
import { ACTION_LABEL } from '#lib/actions.ts';
import { PRIORITY_LABEL, STATUS_LABEL } from '#lib/home.ts';

export type ProposalView = {
	title: string;
	kind: 'edit' | 'create' | 'delete';
	fields?: { label: string; before: string; after: string }[];
};

const FIELD_LABEL: Record<string, string> = {
	name: 'Nome', title: 'Titolo', description: 'Descrizione', status: 'Stato', priority: 'Priorità',
	dueDate: 'Scadenza', done: 'Completato', text: 'Testo', content: 'Contenuto', url: 'Indirizzo'
};
const VALUE: Record<string, Record<string, string>> = { status: STATUS_LABEL, priority: PRIORITY_LABEL };

const show = (key: string, v: unknown): string => {
	if (v === null || v === undefined || v === '') return '—';
	if (typeof v === 'boolean') return v ? 'sì' : 'no';
	return VALUE[key]?.[String(v)] ?? (typeof v === 'object' ? JSON.stringify(v) : String(v));
};

export function describeProposal(p: Proposal): ProposalView {
	const title = (ACTION_LABEL as Record<string, string>)[p.action] ?? 'Proposta';
	if (p.action.endsWith('_CREATE') || p.action === 'FILE_UPLOAD') return { title, kind: 'create' };
	if (p.action.endsWith('_DELETE')) return { title, kind: 'delete' };
	const b = (p.before ?? {}) as Record<string, unknown>;
	const a = (p.after ?? {}) as Record<string, unknown>;
	const fields = Object.keys(a)
		// null = campo non toccato; dueDate "" = scadenza rimossa (è una modifica)
		.filter((k) => k in FIELD_LABEL && a[k] != null && JSON.stringify(a[k]) !== JSON.stringify(b[k]))
		.map((k) => ({ label: FIELD_LABEL[k], before: show(k, b[k]), after: show(k, a[k]) }));
	return { title, kind: 'edit', fields };
}

/** Testo breve dell'elemento coinvolto (per creazioni e cancellazioni). */
export function proposalSubject(p: Proposal): string {
	const fromAfter = p.action.endsWith('_CREATE') || p.action === 'FILE_UPLOAD';
	const s = ((fromAfter ? p.after : p.before) ?? {}) as Record<string, unknown>;
	const name = String(s.fileName ?? s.title ?? s.name ?? s.text ?? '');
	return typeof s.size === 'number' && s.fileName ? `${name} (${s.contentType}, ${fileSize(s.size)})` : name;
}

const fileSize = (bytes: number): string =>
	bytes < 1024 ? `${bytes} B` : bytes < 1048576 ? `${(bytes / 1024).toFixed(1)} KB` : `${(bytes / 1048576).toFixed(1)} MB`;

/** Approva/rifiuta; ritorna un messaggio d'errore ('' se ok). 409 = proposta superata. */
export async function decide(id: string, verb: 'approve' | 'reject'): Promise<string> {
	try {
		await api.send('POST', `/api/proposals/${id}/${verb}`);
		return '';
	} catch (e) {
		if (e instanceof ConflictError) return 'Proposta superata: il progetto è cambiato nel frattempo.';
		return e instanceof ApiError ? e.message : 'Operazione non riuscita.';
	}
}
