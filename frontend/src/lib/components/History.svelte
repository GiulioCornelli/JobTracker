<script lang="ts">
	import type { Action, HistoryEntry } from '#lib/api/types.ts';

	let { entries }: { entries: HistoryEntry[] } = $props();
	const LABEL: Record<Action, string> = {
		PROJECT_CREATE: 'ha creato il progetto', PROJECT_EDIT: 'ha modificato il progetto', PROJECT_DELETE: 'ha eliminato il progetto',
		OBJECTIVE_CREATE: 'ha aggiunto un obiettivo', OBJECTIVE_TOGGLE: 'ha cambiato lo stato di un obiettivo',
		OBJECTIVE_EDIT_OWN: 'ha modificato un obiettivo', OBJECTIVE_EDIT_OTHERS: 'ha modificato un obiettivo', OBJECTIVE_DELETE: 'ha eliminato un obiettivo',
		NOTE_CREATE: 'ha aggiunto una nota', NOTE_EDIT: 'ha modificato una nota', NOTE_DELETE: 'ha eliminato una nota',
		DOCUMENT_CREATE: 'ha aggiunto un documento', DOCUMENT_EDIT: 'ha modificato un documento', DOCUMENT_DELETE: 'ha eliminato un documento',
		FILE_UPLOAD: 'ha caricato un file'
	};
</script>

<section class="card panel" aria-label="Storico">
	<h3>Storico</h3>
	<div class="tl">
		{#each entries as e (e.id)}
			<div>
				<b>{e.actor.name}</b> {LABEL[e.action] ?? e.action}{#if e.approvedBy} (approvato da {e.approvedBy.name}){/if}
				<span>· {new Date(e.createdAt).toLocaleString('it-IT', { dateStyle: 'short', timeStyle: 'short' })}</span>
			</div>
		{:else}
			<p class="empty">Nessuna attività.</p>
		{/each}
	</div>
</section>

<style>
	.panel { padding: 16px 18px; }
	h3 { margin-bottom: 10px; }
	.tl { font-size: 12.5px; }
	.tl div { padding: 6px 0 6px 14px; border-left: 2px solid var(--border); position: relative; }
	.tl div::before { content: ''; position: absolute; left: -5px; top: 12px; width: 8px; height: 8px; border-radius: 50%; background: var(--accent); }
	.tl span { color: var(--muted); }
	.empty { color: var(--muted); margin: 0; }
</style>
