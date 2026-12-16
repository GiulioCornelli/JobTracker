<script lang="ts">
	import { page } from '$app/state';
	import { api } from '#lib/api/client.ts';
	import type { Project, Proposal } from '#lib/api/types.ts';
	import { decide } from '#lib/proposals.ts';
	import { refreshAttention } from '#lib/session.svelte.ts';
	import ProposalCard from '#lib/components/ProposalCard.svelte';

	const id = $derived(page.params.id);
	let project = $state<Project | null>(null);
	let all = $state<Proposal[]>([]);
	let error = $state('');
	let busy = $state(false);
	let tab = $state<'pending' | 'decided'>('pending');

	const pending = $derived(all.filter((p) => p.status === 'PENDING'));
	const decided = $derived(all.filter((p) => p.status !== 'PENDING'));

	async function load() {
		const cur = id;
		try {
			const [pr, list] = await Promise.all([api.get<Project>(`/api/projects/${cur}`), api.get<Proposal[]>('/api/proposals')]);
			if (cur !== id) return;
			project = pr;
			all = list.filter((p) => p.projectId === cur); // il core ordina già per data decrescente
		} catch {
			error = 'Impossibile caricare le proposte.';
		}
	}
	$effect(() => {
		void id;
		void load();
	});

	async function act(p: Proposal, verb: 'approve' | 'reject') {
		busy = true;
		error = await decide(p.id, verb);
		await load();
		await refreshAttention();
		busy = false;
	}
</script>

{#if project}<p class="crumb"><a href="/progetti">Progetti</a> / <a href={`/progetti/${id}`}>{project.name}</a> / Proposte</p>{/if}
<h1>Proposte da approvare</h1>
<p class="sub">{pending.length} in attesa · le modifiche avvengono solo se le approvi</p>
{#if error}<p class="error" role="alert">{error}</p>{/if}
<div class="filters">
	<button class="btn ghost" class:on={tab === 'pending'} onclick={() => (tab = 'pending')}>In attesa · {pending.length}</button>
	<button class="btn ghost" class:on={tab === 'decided'} onclick={() => (tab = 'decided')}>Decise · {decided.length}</button>
</div>
{#each tab === 'pending' ? pending : decided as p (p.id)}
	<ProposalCard {p} {busy} ondecide={tab === 'pending' ? (v) => act(p, v) : undefined} />
{:else}
	<p class="sub">Nessuna proposta.</p>
{/each}

<style>
	.crumb, .sub { color: var(--muted); }
	.sub { margin: 4px 0 16px; }
	.filters { display: flex; gap: 6px; margin-bottom: 14px; }
	.on { background: var(--accent-soft); }
</style>
