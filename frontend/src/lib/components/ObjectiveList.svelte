<script lang="ts">
	import { api, ApiError } from '#lib/api/client.ts';
	import type { Objective, Priority } from '#lib/api/types.ts';
	import { PRIORITY_LABEL } from '#lib/home.ts';
	import { dueState, formatDue } from '#lib/dates.ts';
	import { refreshAttention } from '#lib/session.svelte.ts';
	import ProposedToast from './ProposedToast.svelte';
	import ConfirmDialog from './ConfirmDialog.svelte';

	let { projectId, objectives = $bindable(), today, highlight = '' }: {
		projectId: string; objectives: Objective[]; today: string; highlight?: string;
	} = $props();

	const base = $derived(`/api/projects/${projectId}/objectives`);
	const todo = $derived(objectives.filter((o) => !o.done));
	const done = $derived(objectives.filter((o) => o.done));
	let proposed = $state(false);
	let error = $state('');
	let showDone = $state(false);
	let adding = $state(false);
	let draft = $state({ title: '', priority: 'MEDIUM' as Priority, dueDate: '' });
	let toDelete = $state<Objective | null>(null);
	let editId = $state('');
	let edit = $state({ title: '', priority: 'MEDIUM' as Priority, dueDate: '' });

	// Esito di una scrittura: proposta = nessun cambiamento locale, solo l'avviso.
	async function run(call: () => ReturnType<typeof api.send<Objective>>): Promise<{ data: Objective } | null> {
		error = '';
		proposed = false;
		try {
			const r = await call();
			if (r.kind === 'proposed') {
				proposed = true;
				return null;
			}
			void refreshAttention();
			return r;
		} catch (e) {
			error = e instanceof ApiError ? e.message : 'Operazione non riuscita';
			return null;
		}
	}
	const replace = (o: Objective) => (objectives = objectives.map((x) => (x.id === o.id ? o : x)));

	async function toggle(o: Objective, box: HTMLInputElement) {
		const r = await run(() => api.send<Objective>('PUT', `${base}/${o.id}/done`, { version: o.version, done: !o.done }));
		if (r) replace(r.data);
		else box.checked = o.done; // proposta o errore: il browser l'aveva già spuntata
	}
	async function add(e: SubmitEvent) {
		e.preventDefault();
		const r = await run(() => api.send<Objective>('POST', base, {
			title: draft.title.trim(), description: '', priority: draft.priority, dueDate: draft.dueDate || null
		}));
		if (r) {
			objectives = [...objectives, r.data];
			draft = { title: '', priority: 'MEDIUM', dueDate: '' };
			adding = false;
		}
	}
	function startEdit(o: Objective) {
		editId = o.id;
		edit = { title: o.title, priority: o.priority, dueDate: o.dueDate ?? '' };
	}
	async function save(e: SubmitEvent, o: Objective) {
		e.preventDefault();
		const r = await run(() => api.send<Objective>('PATCH', `${base}/${o.id}`, {
			version: o.version, title: edit.title.trim(), priority: edit.priority, dueDate: edit.dueDate
		}));
		if (r) replace(r.data);
		if (r || proposed) editId = '';
	}

	async function remove() {
		const o = toDelete;
		toDelete = null;
		if (o && (await run(() => api.send<Objective>('DELETE', `${base}/${o.id}?version=${o.version}`)))) {
			objectives = objectives.filter((x) => x.id !== o.id);
		}
	}

	$effect(() => {
		if (highlight && objectives.some((o) => o.id === highlight)) {
			if (objectives.find((o) => o.id === highlight)?.done) showDone = true;
			document.getElementById(`obiettivo-${highlight}`)?.scrollIntoView?.({ block: 'center' });
		}
	});
</script>

{#snippet row(o: Objective)}
	<li id="obiettivo-{o.id}" class="obj" class:done={o.done} class:hl={o.id === highlight}>
		{#if editId === o.id}
			<form class="inline" onsubmit={(e) => save(e, o)}>
				<input aria-label="Titolo" bind:value={edit.title} required maxlength="200" />
				<select aria-label="Priorità" bind:value={edit.priority}>
					{#each Object.entries(PRIORITY_LABEL) as [k, v] (k)}<option value={k}>{v}</option>{/each}
				</select>
				<input type="date" aria-label="Scadenza" bind:value={edit.dueDate} />
				<button class="btn" disabled={!edit.title.trim()}>Salva</button>
				<button type="button" class="btn ghost" onclick={() => (editId = '')}>Annulla</button>
			</form>
		{:else}
			<input type="checkbox" checked={o.done} aria-label={o.title} onchange={(e) => toggle(o, e.currentTarget)} />
			<span class="prio p-{o.priority}" title="Priorità {PRIORITY_LABEL[o.priority]}"></span>
			<span class="t">
				{o.title}
				{#if o.author.kind === 'AI'}<span class="ai">{o.author.name}</span>{/if}
				{#if o.dueDate && !o.done}<span class="due {dueState(o.dueDate, today)}">{formatDue(o.dueDate, today)}</span>{/if}
			</span>
			<button type="button" class="link" onclick={() => startEdit(o)}>Modifica</button>
			<button type="button" class="link" aria-label="Elimina {o.title}" onclick={() => (toDelete = o)}>Elimina</button>
		{/if}
	</li>
{/snippet}

<section class="card panel" aria-label="Obiettivi">
	<h3>Obiettivi <button type="button" class="link" onclick={() => (adding = !adding)}>+ aggiungi</button></h3>
	{#if proposed}<ProposedToast />{/if}
	{#if error}<p class="error" role="alert">{error}</p>{/if}
	{#if adding}
		<form class="inline" onsubmit={add}>
			<input aria-label="Nuovo obiettivo" placeholder="Nuovo obiettivo" bind:value={draft.title} required maxlength="200" />
			<select aria-label="Priorità nuovo obiettivo" bind:value={draft.priority}>
				{#each Object.entries(PRIORITY_LABEL) as [k, v] (k)}<option value={k}>{v}</option>{/each}
			</select>
			<input type="date" aria-label="Scadenza nuovo obiettivo" bind:value={draft.dueDate} />
			<button class="btn" disabled={!draft.title.trim()}>Aggiungi</button>
		</form>
	{/if}
	<ul>{#each todo as o (o.id)}{@render row(o)}{:else}<li class="empty">Nessun obiettivo da fare.</li>{/each}</ul>
	{#if done.length}
		<button type="button" class="link" onclick={() => (showDone = !showDone)}>{showDone ? 'Nascondi' : `+ ${done.length} fatti`}</button>
		{#if showDone}<section aria-label="Fatti"><ul>{#each done as o (o.id)}{@render row(o)}{/each}</ul></section>{/if}
	{/if}
</section>

{#if toDelete}
	<ConfirmDialog title="Elimina obiettivo" text={`Eliminare "${toDelete.title}"?`} onconfirm={remove} oncancel={() => (toDelete = null)} />
{/if}

<style>
	.panel { padding: 16px 18px; }
	h3 { display: flex; justify-content: space-between; margin-bottom: 10px; }
	ul { list-style: none; margin: 0; padding: 0; }
	.obj { display: flex; gap: 10px; align-items: flex-start; padding: 8px 6px; border-top: 1px solid var(--border); }
	.obj.hl { background: var(--accent-soft); border-radius: 8px; }
	.obj.done .t { color: var(--muted); text-decoration: line-through; }
	.t { flex: 1; }
	.prio { width: 8px; height: 8px; border-radius: 50%; margin-top: 7px; flex: none; background: var(--muted); }
	.p-HIGH { background: var(--accent); }
	.p-MEDIUM { background: var(--warn); }
	.ai { font-size: 11px; margin-left: 6px; padding: 1px 8px; border-radius: 999px; background: var(--accent-soft); color: var(--accent-strong); }
	.due { font-size: 12px; margin-left: 8px; color: var(--muted); }
	.due.late { color: var(--danger); }
	.due.soon { color: var(--warn); }
	.link { background: none; border: 0; color: var(--accent-strong); cursor: pointer; font: inherit; font-size: 12px; padding: 0; }
	.inline { display: flex; flex-wrap: wrap; gap: 6px; flex: 1; margin-bottom: 8px; }
	.inline input:not([type='date']) { flex: 1; min-width: 160px; }
	.inline input, .inline select { font: inherit; color: var(--text); background: var(--surface-2); border: 1px solid var(--border); border-radius: 8px; padding: 5px 8px; }
	.empty { color: var(--muted); padding: 8px 0; }
</style>
