<script lang="ts">
	import type { ProjectSummary } from '#lib/api/types.ts';
	import { PRIORITY_LABEL, STATUS_LABEL } from '#lib/home.ts';
	import { dueState, formatDue } from '#lib/dates.ts';

	let { p, today }: { p: ProjectSummary; today: string } = $props();
</script>

<a class="card pc" href={`/progetti/${p.id}`}>
	<div class="tags">
		<span class="tag pri-{p.priority}">{PRIORITY_LABEL[p.priority]}</span>
		<span class="tag">{STATUS_LABEL[p.status]}</span>
	</div>
	<h3>{p.name}</h3>
	<div class="bar" role="progressbar" aria-label="Avanzamento" aria-valuenow={p.percentDone} aria-valuemin="0" aria-valuemax="100">
		<i style:width="{p.percentDone}%"></i>
	</div>
	<p class="meta">
		<span>{p.doneObjectives} / {p.totalObjectives} obiettivi</span>
		{#if p.dueDate}<span class="due {dueState(p.dueDate, today)}">scade: {formatDue(p.dueDate, today)}</span>{/if}
		{#if p.stale}<span class="due soon">fermo</span>{/if}
	</p>
</a>

<style>
	.pc { display: block; padding: 16px; color: inherit; text-decoration: none; transition: border-color 0.15s ease; }
	.pc:hover { border-color: var(--accent); }
	.tags { display: flex; gap: 6px; margin-bottom: 8px; }
	.tag { font-size: 11px; padding: 1px 8px; border-radius: 999px; background: var(--surface-2); color: var(--muted); }
	.pri-HIGH { background: var(--accent-soft); color: var(--accent-strong); }
	h3 { font-size: 17px; margin-bottom: 10px; }
	.bar { height: 6px; border-radius: 3px; background: var(--surface-2); overflow: hidden; }
	.bar i { display: block; height: 100%; background: var(--accent); }
	.meta { display: flex; justify-content: space-between; gap: 8px; margin: 8px 0 0; font-size: 12px; color: var(--muted); }
	.due.late { color: var(--danger); }
	.due.soon { color: var(--warn); }
</style>
