<script lang="ts">
	import type { Proposal } from '#lib/api/types.ts';
	import { describeProposal, proposalSubject } from '#lib/proposals.ts';

	let { p, busy = false, ondecide }: { p: Proposal; busy?: boolean; ondecide?: (verb: 'approve' | 'reject') => void } = $props();
	const d = $derived(describeProposal(p));
	const subject = $derived(proposalSubject(p));
</script>

<div class="card prop">
	<div class="body">
		<div class="ptitle"><span class="pill">{p.actor.name}</span><b>{d.title}</b><span class="when">· {new Date(p.createdAt).toLocaleString('it-IT')}</span></div>
		{#if subject && d.kind === 'edit'}<div class="preview">{subject}</div>{/if}
		{#if d.kind === 'edit' && d.fields?.length}
			<div class="diff">
				{#each d.fields ?? [] as f (f.label)}
					<span class="k">{f.label}</span><span class="old">{f.before}</span><span class="newv">{f.after}</span>
				{/each}
			</div>
		{:else if subject && d.kind !== 'edit'}
			<div class="preview" class:del={d.kind === 'delete'}>{subject}</div>
		{/if}
	</div>
	{#if ondecide}
		<div class="acts">
			<button class="btn" disabled={busy} onclick={() => ondecide('approve')}>Approva</button>
			<button class="btn ghost" disabled={busy} onclick={() => ondecide('reject')}>Rifiuta</button>
		</div>
	{:else}
		<span class="st {p.status.toLowerCase()}">{{ APPROVED: 'approvata', REJECTED: 'rifiutata', SUPERSEDED: 'superata', PENDING: 'in attesa' }[p.status]}</span>
	{/if}
</div>

<style>
	.prop { display: flex; justify-content: space-between; gap: 16px; padding: 14px 18px; margin-bottom: 12px; align-items: flex-start; }
	.ptitle { display: flex; gap: 8px; align-items: center; margin-bottom: 8px; }
	.pill { background: var(--accent-soft); color: var(--accent-strong); border-radius: 999px; font-size: 11px; padding: 1px 8px; }
	.when { color: var(--muted); font-size: 12px; }
	.diff { display: grid; grid-template-columns: auto 1fr 1fr; gap: 4px 12px; font-size: 13px; }
	.k { color: var(--muted); }
	.old { color: var(--muted); text-decoration: line-through; }
	.newv { color: var(--text); }
	.preview { font-size: 13px; }
	.preview.del { text-decoration: line-through; color: var(--muted); }
	.acts { display: flex; gap: 6px; }
	.st { font-size: 12px; color: var(--muted); }
	.st.approved { color: var(--accent-strong); }
	.st.rejected { color: var(--danger); }
	.st.superseded { color: var(--warn); }
</style>
