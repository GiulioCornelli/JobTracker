<script lang="ts">
	import { page } from '$app/state';
	import { api, ApiError } from '#lib/api/client.ts';
	import type { HistoryEntry, Note, Objective, Project, Proposal } from '#lib/api/types.ts';
	import { PRIORITY_LABEL, STATUS_LABEL } from '#lib/home.ts';
	import { dueState, formatDue, localToday } from '#lib/dates.ts';
	import ObjectiveList from '#lib/components/ObjectiveList.svelte';
	import NoteBoard from '#lib/components/NoteBoard.svelte';
	import History from '#lib/components/History.svelte';
	import Documents from '#lib/components/Documents.svelte';

	const id = $derived(page.params.id);
	const today = localToday();
	let project = $state<Project | null>(null);
	let objectives = $state<Objective[]>([]);
	let notes = $state<Note[]>([]);
	let history = $state<HistoryEntry[]>([]);
	let pending = $state(0);
	let error = $state('');
	let tab = $state<'obiettivi' | 'bacheca' | 'documenti' | 'storico'>('obiettivi');
	const highlight = $derived(page.url.hash.startsWith('#obiettivo-') ? page.url.hash.slice('#obiettivo-'.length) : '');

	const doneCount = $derived(objectives.filter((o) => o.done).length);
	const percent = $derived(objectives.length ? Math.round((doneCount / objectives.length) * 100) : 0);

	// ricarica quando cambia il progetto nell'URL; una risposta arrivata dopo il cambio si scarta
	$effect(() => {
		const cur = id;
		project = null;
		objectives = notes = history = [];
		pending = 0;
		error = '';
		void load(cur);
	});

	async function load(cur: string | undefined) {
		try {
			const base = `/api/projects/${cur}`;
			const [p, o, n, h, all] = await Promise.all([
				api.get<Project>(base),
				api.get<Objective[]>(`${base}/objectives`),
				api.get<Note[]>(`${base}/notes`),
				api.get<HistoryEntry[]>(`${base}/history?limit=50`),
				api.get<Proposal[]>('/api/proposals?status=PENDING')
			]);
			if (cur !== id) return;
			[project, objectives, notes, history] = [p, o, n, h];
			pending = all.filter((x) => x.projectId === cur).length;
		} catch (e) {
			if (cur !== id) return;
			error = e instanceof ApiError && e.status === 404 ? 'Progetto non trovato.' : 'Impossibile caricare il progetto.';
		}
	}
</script>

{#if error}<p class="error" role="alert">{error}</p>{/if}
{#if project}
	<p class="crumb"><a href="/progetti">Progetti</a> / {project.name}</p>
	<div class="head">
		<div>
			<h1>{project.name}</h1>
			<p class="pills">
				<span class="pill">priorità {PRIORITY_LABEL[project.priority]}</span>
				<span class="pill">{STATUS_LABEL[project.status]}</span>
				{#if project.dueDate}<span class="pill {dueState(project.dueDate, today)}">scade: {formatDue(project.dueDate, today)}</span>{/if}
			</p>
		</div>
		<a class="btn ghost" href={`/progetti/${id}/modifica`}>Modifica</a>
	</div>
	{#if project.description}<p class="desc">{project.description}</p>{/if}
	<div class="bar" role="progressbar" aria-label="Avanzamento" aria-valuenow={percent} aria-valuemin="0" aria-valuemax="100"><i style:width="{percent}%"></i></div>
	<p class="meta">{doneCount} di {objectives.length} obiettivi raggiunti</p>

	{#if pending}
		<div class="card prop">
			<span><b>{pending} {pending === 1 ? 'proposta' : 'proposte'}</b> in attesa</span>
			<a class="btn" href={`/progetti/${id}/proposte`}>Rivedi</a>
		</div>
	{/if}

	<div class="tabs" role="tablist">
		{#each ['obiettivi', 'bacheca', 'documenti', 'storico'] as const as t (t)}
			<button role="tab" aria-selected={tab === t} class:on={tab === t} onclick={() => (tab = t)}>{t}</button>
		{/each}
	</div>
	<div class="grid">
		<div class="col" class:off={tab !== 'obiettivi'}><ObjectiveList projectId={id!} bind:objectives {today} {highlight} /></div>
		<div class="col" class:off={tab !== 'bacheca'}><NoteBoard projectId={id!} bind:notes /></div>
		<div class="col" class:off={tab !== 'documenti'} id="documenti-slot"><Documents projectId={id!} /></div>
		<div class="col" class:off={tab !== 'storico'}><History entries={history} /></div>
	</div>
{/if}

<style>
	.crumb { color: var(--muted); font-size: 12px; margin: 0 0 6px; }
	.head { display: flex; justify-content: space-between; align-items: flex-start; gap: 20px; }
	.head .btn { text-decoration: none; }
	.pills { display: flex; flex-wrap: wrap; gap: 6px; margin: 8px 0 0; }
	.pill { font-size: 11px; padding: 1px 8px; border-radius: 999px; background: var(--surface-2); color: var(--muted); }
	.pill.late { color: var(--danger); }
	.pill.soon { color: var(--warn); }
	.desc { max-width: 720px; margin: 10px 0 14px; white-space: pre-wrap; }
	.bar { height: 6px; max-width: 720px; border-radius: 3px; background: var(--surface-2); overflow: hidden; }
	.bar i { display: block; height: 100%; background: var(--accent); }
	.meta { max-width: 720px; font-size: 12px; color: var(--muted); margin: 4px 0 0; }
	.prop { padding: 12px 16px; margin-top: 14px; display: flex; justify-content: space-between; align-items: center; border-left: 3px solid var(--accent); }
	.prop .btn { text-decoration: none; }
	.tabs { display: none; gap: 6px; margin: 16px 0 10px; }
	.tabs button { font: inherit; text-transform: capitalize; border: 0; border-radius: 7px; padding: 4px 10px; background: none; color: var(--muted); cursor: pointer; }
	.tabs button.on { background: var(--surface-2); color: var(--text); }
	.grid { display: grid; grid-template-columns: 1.25fr 1fr; gap: 18px; margin-top: 20px; align-items: start; }
	.col { display: grid; gap: 18px; }
	@media (max-width: 700px) {
		.tabs { display: flex; overflow-x: auto; }
		.grid { grid-template-columns: 1fr; margin-top: 0; }
		.col.off { display: none; }
	}
</style>
