<script lang="ts">
	import { api, ApiError } from '#lib/api/client.ts';
	import type { Note } from '#lib/api/types.ts';
	import ProposedToast from './ProposedToast.svelte';
	import ConfirmDialog from './ConfirmDialog.svelte';

	let { projectId, notes = $bindable() }: { projectId: string; notes: Note[] } = $props();
	const base = $derived(`/api/projects/${projectId}/notes`);
	let text = $state('');
	let adding = $state(false);
	let proposed = $state(false);
	let error = $state('');
	let toDelete = $state<Note | null>(null);
	let editId = $state('');
	let editText = $state('');

	async function run<T>(call: () => ReturnType<typeof api.send<T>>): Promise<{ data: T } | null> {
		error = '';
		proposed = false;
		try {
			const r = await call();
			if (r.kind === 'proposed') {
				proposed = true;
				return null;
			}
			return r;
		} catch (e) {
			error = e instanceof ApiError ? e.message : 'Operazione non riuscita';
			return null;
		}
	}
	async function add(e: SubmitEvent) {
		e.preventDefault();
		const r = await run(() => api.send<Note>('POST', base, { text: text.trim() }));
		if (r) {
			notes = [r.data, ...notes];
			text = '';
			adding = false;
		}
	}
	async function save(e: SubmitEvent, n: Note) {
		e.preventDefault();
		const r = await run(() => api.send<Note>('PATCH', `${base}/${n.id}`, { version: n.version, text: editText.trim() }));
		if (r) notes = notes.map((x) => (x.id === n.id ? r.data : x));
		if (r || proposed) editId = '';
	}
	async function remove() {
		const n = toDelete;
		toDelete = null;
		if (n && (await run(() => api.send('DELETE', `${base}/${n.id}?version=${n.version}`)))) notes = notes.filter((x) => x.id !== n.id);
	}
</script>

<section class="card panel" aria-label="Bacheca">
	<h3>Bacheca <button type="button" class="link" onclick={() => (adding = !adding)}>+ nota</button></h3>
	{#if proposed}<ProposedToast />{/if}
	{#if error}<p class="error" role="alert">{error}</p>{/if}
	{#if adding}
		<form onsubmit={add}>
			<textarea aria-label="Testo della nota" bind:value={text} rows="3" maxlength="10000" required></textarea>
			<button class="btn" disabled={!text.trim()}>Aggiungi nota</button>
		</form>
	{/if}
	<div class="notes">
		{#each notes as n (n.id)}
			<article class="card note">
				{#if editId === n.id}
					<form onsubmit={(e) => save(e, n)}>
						<textarea aria-label="Modifica nota" bind:value={editText} rows="3" maxlength="10000" required></textarea>
						<button class="btn" disabled={!editText.trim()}>Salva</button>
						<button type="button" class="btn ghost" onclick={() => (editId = '')}>Annulla</button>
					</form>
				{:else}
					<p>{n.text}</p>
					<div class="by">
						{n.author.kind === 'AI' ? n.author.name : 'Tu'} · {new Date(n.createdAt).toLocaleDateString('it-IT')}
						<span>
							<button type="button" class="link" onclick={() => { editId = n.id; editText = n.text; }}>Modifica</button>
							<button type="button" class="link" onclick={() => (toDelete = n)}>Elimina</button>
						</span>
					</div>
				{/if}
			</article>
		{:else}
			<p class="empty">Nessuna nota.</p>
		{/each}
	</div>
</section>
{#if toDelete}
	<ConfirmDialog title="Elimina nota" text="La nota verrà eliminata." onconfirm={remove} oncancel={() => (toDelete = null)} />
{/if}

<style>
	.panel { padding: 16px 18px; }
	h3 { display: flex; justify-content: space-between; margin-bottom: 10px; }
	.notes { display: grid; gap: 8px; }
	.note { padding: 10px 12px; box-shadow: none; }
	.note p { margin: 0 0 4px; white-space: pre-wrap; overflow-wrap: anywhere; }
	.by { font-size: 12px; color: var(--muted); display: flex; justify-content: space-between; }
	.link { background: none; border: 0; color: var(--accent-strong); cursor: pointer; font: inherit; font-size: 12px; padding: 0; }
	textarea { width: 100%; font: inherit; color: var(--text); background: var(--surface-2); border: 1px solid var(--border); border-radius: 8px; padding: 8px; margin-bottom: 6px; }
	.empty { color: var(--muted); margin: 0; }
</style>
