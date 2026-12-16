<script lang="ts">
	import { onMount } from 'svelte';
	import { api } from '#lib/api/client.ts';
	import { loadAlerts, alertCount, type Alerts } from '#lib/alerts.ts';
	import { dueState, formatDue, localToday } from '#lib/dates.ts';
	import { decide } from '#lib/proposals.ts';
	import { refreshAttention, session } from '#lib/session.svelte.ts';

	const today = localToday();
	let a = $state<Alerts | null>(null);
	let names = $state<Record<string, string>>({});
	let error = $state('');
	let busy = $state(false);

	async function load() {
		try {
			a = await loadAlerts(api);
			session.attention = alertCount(a);
			const s = await api.get<{ id: string; name: string }[]>('/api/projects');
			names = Object.fromEntries(s.map((p) => [p.id, p.name]));
		} catch {
			error = 'Impossibile caricare gli avvisi.';
		}
	}
	onMount(load);

	async function act(id: string, verb: 'approve' | 'reject') {
		busy = true;
		error = '';
		const msg = await decide(id, verb);
		await load();
		await refreshAttention();
		if (msg) error = msg;
		busy = false;
	}
	const title = (p: { after: unknown }) => ((p.after as { name?: string } | null)?.name ?? 'Nuovo progetto');
</script>

<h1>Avvisi</h1>
<p class="sub">Quello che richiede la tua attenzione. Ogni voce porta dove serve.</p>
{#if error}<p class="error" role="alert">{error}</p>{/if}
{#if a}
	{#if alertCount(a) === 0 && a.fermi.length === 0}<p class="sub">Niente da segnalare.</p>{/if}

	{#if a.scadenze.length}
		<section class="card g"><h2>Scadenze <span class="n">{a.scadenze.length}</span></h2>
			{#each a.scadenze as d (d.objectiveId)}
				<div class="row">
					<span>{d.title} · <span class="m">{d.projectName}</span> <span class="when {dueState(d.dueDate, today)}">{formatDue(d.dueDate, today)}</span></span>
					<a href={`/progetti/${d.projectId}#obiettivo-${d.objectiveId}`}>Apri ›</a>
				</div>
			{/each}
		</section>
	{/if}

	{#if a.perProgetto.length}
		<section class="card g"><h2>Proposte delle AI <span class="m">per progetto</span></h2>
			{#each a.perProgetto as g (g.projectId)}
				<div class="row">
					<span>{names[g.projectId] ?? 'Progetto'} · {g.proposals.length} {g.proposals.length === 1 ? 'proposta' : 'proposte'} di {[...new Set(g.proposals.map((p) => p.actor.name))].join(', ')}</span>
					<a href={`/progetti/${g.projectId}/proposte`}>Rivedi ›</a>
				</div>
			{/each}
		</section>
	{/if}

	{#if a.progettiProposti.length}
		<section class="card g"><h2>Progetti proposti dalle AI <span class="n">{a.progettiProposti.length}</span></h2>
			{#each a.progettiProposti as p (p.id)}
				<div class="row" data-proposal-id={p.id}>
					<span>{title(p)} · <span class="m">{p.actor.name}</span></span>
					<span class="acts">
						<button class="btn" data-action="approve" data-proposal-id={p.id} disabled={busy} onclick={() => act(p.id, 'approve')}>Crea</button>
						<button class="btn ghost" data-action="reject" data-proposal-id={p.id} disabled={busy} onclick={() => act(p.id, 'reject')}>Rifiuta</button>
					</span>
				</div>
			{/each}
		</section>
	{/if}

	{#if a.noteGenerali.length}
		<section class="card g"><h2>Note generali proposte dalle AI <span class="n">{a.noteGenerali.length}</span></h2>
			{#each a.noteGenerali as p (p.id)}
				<div class="row"><span>{p.action === 'NOTE_CREATE' ? 'Nuova nota' : 'Modifica nota'} · <span class="m">{p.actor.name}</span></span><a href="/note">Apri ›</a></div>
			{/each}
		</section>
	{/if}

	{#if a.fermi.length}
		<section class="card g"><h2>Progetti fermi <span class="m">da più di 3 settimane</span></h2>
			{#each a.fermi as s (s.id)}
				<div class="row"><span>{s.name} · <span class="m">nessuna attività da {Math.floor((Date.parse(today) - Date.parse(s.lastActivityAt)) / 86_400_000)} giorni</span></span><a href={`/progetti/${s.id}`}>Apri ›</a></div>
			{/each}
		</section>
	{/if}
{/if}

<style>
	.sub { color: var(--muted); margin: 4px 0 20px; }
	.g { padding: 16px 18px; margin-bottom: 14px; }
	h2 { font-size: 16px; margin-bottom: 8px; }
	.n { background: var(--accent); color: #fff; border-radius: 999px; font-size: 11px; padding: 0 7px; }
	.m { color: var(--muted); font-size: 12px; font-weight: 400; }
	.row { display: flex; justify-content: space-between; gap: 12px; padding: 8px 0; border-top: 1px solid var(--border); align-items: center; }
	.row a { text-decoration: none; white-space: nowrap; }
	.when { font-size: 12px; margin-left: 6px; color: var(--muted); }
	.when.late { color: var(--danger); }
	.when.soon { color: var(--warn); }
	.acts { display: flex; gap: 6px; }
</style>
