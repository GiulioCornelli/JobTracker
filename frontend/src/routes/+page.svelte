<script lang="ts">
	import { onMount } from 'svelte';
	import { api } from '#lib/api/client.ts';
	import type { DueObjective, Note, ProjectSummary } from '#lib/api/types.ts';
	import { countByStatus, pickFeatured, STATUS_LABEL } from '#lib/home.ts';
	import { localToday } from '#lib/dates.ts';
	import { shouldShowPopup } from '#lib/duepopup.ts';
	import { session } from '#lib/session.svelte.ts';
	import ProjectCard from '#lib/components/ProjectCard.svelte';
	import DuePopup from '#lib/components/DuePopup.svelte';

	const today = localToday();
	let summaries = $state<ProjectSummary[]>([]);
	let notes = $state<Note[]>([]);
	let due = $state<DueObjective[]>([]);
	let popup = $state(false);
	let loading = $state(true);
	let error = $state('');
	let text = $state('');
	let info = $state('');

	const counts = $derived(countByStatus(summaries));
	const featured = $derived(pickFeatured(summaries));

	onMount(async () => {
		try {
			[summaries, notes] = await Promise.all([
				api.get<ProjectSummary[]>('/api/projects'),
				api.get<Note[]>('/api/notes')
			]);
			// il popup è secondario: se fallisce non blocca la home
			due = await api.get<DueObjective[]>('/api/objectives/due?withinDays=3').catch(() => []);
			popup = shouldShowPopup(due.length, today);
		} catch {
			error = 'Impossibile caricare la home.';
		} finally {
			loading = false;
		}
	});

	async function addNote(e: SubmitEvent) {
		e.preventDefault();
		if (!text.trim()) return;
		try {
			const r = await api.send<Note>('POST', '/api/notes', { text });
			if (r.kind === 'done') notes = [r.data, ...notes];
			else info = 'Proposta inviata: la nota comparirà dopo l’approvazione.';
			text = '';
		} catch {
			error = 'Impossibile aggiungere la nota.';
		}
	}
</script>

<h1>Buongiorno</h1>
{#if session.attention > 0}
	<p class="sub"><a href="/avvisi">{session.attention} {session.attention === 1 ? 'avviso richiede' : 'avvisi richiedono'} attenzione</a></p>
{/if}
{#if error}<p class="error" role="alert">{error}</p>{/if}

{#if !loading}
	<section class="counts" aria-label="Progetti per stato">
		{#each ['IDEA', 'IN_PROGRESS', 'PAUSED', 'DONE'] as const as s (s)}
			<div class="card c"><b>{counts[s]}</b><span>{STATUS_LABEL[s]}</span></div>
		{/each}
	</section>

	<div class="head"><h2>In primo piano</h2><a href="/progetti">Tutti i progetti →</a></div>
	{#if featured.length}
		<section class="grid">
			{#each featured as p (p.id)}<ProjectCard {p} {today} />{/each}
		</section>
	{:else}
		<p class="sub">Nessun progetto attivo.</p>
	{/if}

	<div class="head"><h2>Bacheca generale</h2></div>
	<form class="add" onsubmit={addNote}>
		<input bind:value={text} placeholder="Scrivi una nota…" aria-label="Nuova nota" maxlength="10000" />
		<button class="btn" disabled={!text.trim()}>+ nuova nota</button>
	</form>
	{#if info}<p class="sub" role="status">{info}</p>{/if}
	<ul class="notes">
		{#each notes as n (n.id)}
			<li class="card"><p>{n.text}</p><small>{n.author.name}{n.author.kind === 'AI' ? ' (AI)' : ''}</small></li>
		{/each}
	</ul>
{/if}

{#if popup}<DuePopup {due} {today} />{/if}

<style>
	.sub { color: var(--muted); margin: 4px 0 20px; }
	.counts { display: grid; grid-template-columns: repeat(4, 1fr); gap: 12px; margin-bottom: 28px; }
	.c { padding: 14px 16px; display: flex; flex-direction: column; }
	.c b { font: 600 28px 'Source Serif 4 Variable', Georgia, serif; }
	.c span { color: var(--muted); font-size: 12px; }
	.head { display: flex; justify-content: space-between; align-items: baseline; margin: 24px 0 12px; }
	.head a { font-size: 13px; text-decoration: none; }
	.grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(260px, 1fr)); gap: 14px; }
	.add { display: flex; gap: 8px; }
	.add input { flex: 1; font: inherit; color: var(--text); background: var(--surface-2); border: 1px solid var(--border); border-radius: 8px; padding: 8px 10px; }
	.notes { list-style: none; padding: 0; margin: 12px 0 0; display: grid; gap: 10px; }
	.notes li { padding: 12px 14px; }
	.notes p { margin: 0 0 4px; white-space: pre-wrap; overflow-wrap: anywhere; }
	small { color: var(--muted); }
	@media (max-width: 599px) { .counts { grid-template-columns: repeat(2, 1fr); } }
</style>
