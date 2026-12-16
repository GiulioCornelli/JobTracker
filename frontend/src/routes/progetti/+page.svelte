<script lang="ts">
	import { onMount } from 'svelte';
	import { api } from '#lib/api/client.ts';
	import type { Priority, ProjectStatus, ProjectSummary } from '#lib/api/types.ts';
	import { PRIORITY_LABEL, PRIORITY_RANK, STATUS_LABEL } from '#lib/home.ts';
	import { localToday } from '#lib/dates.ts';
	import ProjectCard from '#lib/components/ProjectCard.svelte';

	const today = localToday();
	let all = $state<ProjectSummary[]>([]);
	let loading = $state(true);
	let error = $state('');
	let status = $state<ProjectStatus | ''>('');
	let priority = $state<Priority | ''>('');
	let q = $state('');
	let sort = $state<'priority' | 'activity' | 'due'>('activity');

	onMount(async () => {
		try {
			all = await api.get<ProjectSummary[]>('/api/projects');
		} catch {
			error = 'Impossibile caricare i progetti.';
		} finally {
			loading = false;
		}
	});

	const shown = $derived(
		all
			.filter((p) => (!status || p.status === status) && (!priority || p.priority === priority))
			.filter((p) => p.name.toLowerCase().includes(q.trim().toLowerCase()))
			.sort((a, b) =>
				sort === 'priority'
					? PRIORITY_RANK[a.priority] - PRIORITY_RANK[b.priority]
					: sort === 'due'
						? Number(!a.dueDate) - Number(!b.dueDate) || (a.dueDate ?? '').localeCompare(b.dueDate ?? '')
						: b.lastActivityAt.localeCompare(a.lastActivityAt)
			)
	);
</script>

<div class="head">
	<h1>Tutti i progetti</h1>
	<a class="btn" href="/progetti/nuovo">+ nuovo progetto</a>
</div>
<div class="filters">
	<input type="search" bind:value={q} placeholder="Cerca per nome" aria-label="Cerca per nome" />
	<select bind:value={status} aria-label="Stato">
		<option value="">Tutti gli stati</option>
		{#each Object.entries(STATUS_LABEL) as [k, v] (k)}<option value={k}>{v}</option>{/each}
	</select>
	<select bind:value={priority} aria-label="Priorità">
		<option value="">Tutte le priorità</option>
		{#each Object.entries(PRIORITY_LABEL) as [k, v] (k)}<option value={k}>{v}</option>{/each}
	</select>
	<select bind:value={sort} aria-label="Ordina per">
		<option value="activity">Ultima attività</option>
		<option value="priority">Priorità</option>
		<option value="due">Scadenza</option>
	</select>
</div>
{#if error}<p class="error" role="alert">{error}</p>{/if}
{#if !loading && !error}
	{#if shown.length}
		<section class="grid">{#each shown as p (p.id)}<ProjectCard {p} {today} />{/each}</section>
	{:else}
		<p class="empty">Nessun progetto corrisponde ai filtri.</p>
	{/if}
{/if}

<style>
	.head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 16px; }
	.head .btn { text-decoration: none; }
	.filters { display: flex; flex-wrap: wrap; gap: 8px; margin-bottom: 18px; }
	.filters input, .filters select { font: inherit; color: var(--text); background: var(--surface-2); border: 1px solid var(--border); border-radius: 8px; padding: 7px 10px; }
	.filters input { flex: 1; min-width: 180px; }
	.grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(260px, 1fr)); gap: 14px; }
	.empty { color: var(--muted); }
</style>
