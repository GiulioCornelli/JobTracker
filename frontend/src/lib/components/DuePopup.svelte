<script lang="ts">
	import { onMount } from 'svelte';
	import { api } from '#lib/api/client.ts';
	import type { DueObjective } from '#lib/api/types.ts';
	import { formatDue, dueState, localToday } from '#lib/dates.ts';
	import { markPopupShown, shouldShowPopup } from '#lib/duepopup.ts';

	const today = localToday();
	let due = $state<DueObjective[]>([]);
	let dlg: HTMLDialogElement | undefined = $state();

	// montato dalla shell: una volta per apertura dell'app, su qualunque rotta autenticata
	onMount(async () => {
		try {
			const r = await api.get<DueObjective[]>('/api/objectives/due?withinDays=3');
			if (!Array.isArray(r) || !shouldShowPopup(r.length, today)) return;
			due = r;
			// la data si salva subito: un clic su una riga smonta il dialog senza evento close
			markPopupShown(today);
		} catch {
			/* il popup è secondario */
		}
	});

	// il dialog nativo è modale: focus e Esc li gestisce il browser
	$effect(() => {
		if (dlg && !dlg.open) dlg.showModal();
	});
</script>

{#if due.length}
<dialog bind:this={dlg} class="card" aria-labelledby="dp-t">
	<h2 id="dp-t">Scadenze in arrivo</h2>
	<p class="sub">Obiettivi non completati scaduti o in scadenza entro 3 giorni.</p>
	<ul>
		{#each due as d (d.objectiveId)}
			<li>
				<a href={`/progetti/${d.projectId}#obiettivo-${d.objectiveId}`} onclick={() => dlg?.close()}>
					<span class="t">{d.title}</span>
					<span class="p">{d.projectName}</span>
				</a>
				<span class="when {dueState(d.dueDate, today)}">{formatDue(d.dueDate, today)}</span>
			</li>
		{/each}
	</ul>
	<div class="act">
		<a href="/avvisi" class="btn ghost" onclick={() => dlg?.close()}>Vedi tutti gli avvisi</a>
		<button class="btn" onclick={() => dlg?.close()}>Ho capito</button>
	</div>
</dialog>
{/if}

<style>
	dialog { color: var(--text); padding: 22px; width: min(480px, calc(100vw - 32px)); }
	dialog::backdrop { background: rgba(0, 0, 0, 0.55); }
	.sub { color: var(--muted); margin: 4px 0 12px; }
	ul { list-style: none; margin: 0; padding: 0; }
	li { display: flex; justify-content: space-between; gap: 12px; padding: 10px 0; border-top: 1px solid var(--border); align-items: center; }
	li a { color: var(--text); text-decoration: none; display: flex; flex-direction: column; }
	li a:hover .t { color: var(--accent-strong); }
	.p { font-size: 12px; color: var(--muted); }
	.when { font-size: 12px; white-space: nowrap; color: var(--muted); }
	.when.late { color: var(--danger); }
	.when.soon { color: var(--warn); }
	.act { display: flex; justify-content: flex-end; gap: 8px; margin-top: 16px; }
	.act a { text-decoration: none; }
</style>
