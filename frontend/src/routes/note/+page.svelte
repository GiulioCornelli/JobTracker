<script lang="ts">
	import { api, ApiError, ConflictError } from '#lib/api/client.ts';
	import type { Note, ProjectSummary } from '#lib/api/types.ts';
	import ProposedToast from '#lib/components/ProposedToast.svelte';
	import ConfirmDialog from '#lib/components/ConfirmDialog.svelte';
	import ConflictBanner from '#lib/components/ConflictBanner.svelte';

	let notes = $state<Note[]>([]);
	let projects = $state<ProjectSummary[]>([]);
	let text = $state('');
	let proposed = $state(false);
	let error = $state('');
	let conflict = $state(false);
	let toDelete = $state<Note | null>(null);
	let editId = $state('');
	let editText = $state('');
	let moveId = $state('');
	let target = $state('');

	async function load() {
		conflict = false;
		[notes, projects] = await Promise.all([api.get<Note[]>('/api/notes'), api.get<ProjectSummary[]>('/api/projects')]);
	}
	$effect(() => {
		load().catch(() => (error = 'Impossibile caricare le note'));
	});

	// true = eseguito; una 202 è solo una proposta e non cambia la lista.
	async function run<T>(call: () => ReturnType<typeof api.send<T>>, ok: (d: T) => void): Promise<boolean> {
		error = '';
		proposed = false;
		try {
			const r = await call();
			if (r.kind === 'proposed') proposed = true;
			else ok(r.data);
			return true;
		} catch (e) {
			if (e instanceof ConflictError) conflict = true;
			else error = e instanceof ApiError ? e.message : 'Operazione non riuscita';
			return false;
		}
	}
	async function add(e: SubmitEvent) {
		e.preventDefault();
		if (await run(() => api.send<Note>('POST', '/api/notes', { text: text.trim() }), (n) => (notes = [n, ...notes]))) text = '';
	}
	async function save(e: SubmitEvent, n: Note) {
		e.preventDefault();
		const body = { version: n.version, text: editText.trim() };
		if (await run(() => api.send<Note>('PATCH', `/api/notes/${n.id}`, body), (u) => (notes = notes.map((x) => (x.id === n.id ? u : x))))) editId = '';
	}
	async function remove() {
		const n = toDelete!;
		toDelete = null;
		await run(() => api.send('DELETE', `/api/notes/${n.id}?version=${n.version}`), () => (notes = notes.filter((x) => x.id !== n.id)));
	}
	async function move(e: SubmitEvent, n: Note) {
		e.preventDefault();
		const body = { version: n.version, projectId: target };
		if (await run(() => api.send('PUT', `/api/notes/${n.id}/project`, body), () => (notes = notes.filter((x) => x.id !== n.id)))) moveId = '';
	}
</script>

<h1>Note</h1>
{#if conflict}<ConflictBanner message="La nota è stata modificata nel frattempo." onreload={() => load()} />{/if}
{#if proposed}<ProposedToast />{/if}
{#if error}<p class="error" role="alert">{error}</p>{/if}
<form onsubmit={add} class="add">
	<textarea aria-label="Testo della nota" bind:value={text} rows="3" maxlength="10000" required></textarea>
	<button class="btn" disabled={!text.trim()}>Aggiungi nota</button>
</form>
<div class="notes">
	{#each notes as n (n.id)}
		<article class="card note">
			{#if editId === n.id}
				<form onsubmit={(e) => save(e, n)}>
					<textarea aria-label="Modifica nota" bind:value={editText} rows="3" maxlength="10000" required></textarea>
					<button class="btn" disabled={!editText.trim()}>Salva</button>
					<button type="button" class="btn ghost" onclick={() => (editId = '')}>Annulla</button>
				</form>
			{:else if moveId === n.id}
				<p>{n.text}</p>
				<form onsubmit={(e) => move(e, n)}>
					<select aria-label="Progetto" bind:value={target} required>
						<option value="" disabled>Scegli un progetto</option>
						{#each projects as p (p.id)}<option value={p.id}>{p.name}</option>{/each}
					</select>
					<button class="btn" disabled={!target}>Sposta</button>
					<button type="button" class="btn ghost" onclick={() => (moveId = '')}>Annulla</button>
				</form>
			{:else}
				<p>{n.text}</p>
				<div class="by">
					{n.author.kind === 'AI' ? n.author.name : 'Tu'} · {new Date(n.createdAt).toLocaleDateString('it-IT')}
					<span>
						<button type="button" class="link" onclick={() => { editId = n.id; editText = n.text; }}>Modifica</button>
						<button type="button" class="link" onclick={() => { moveId = n.id; target = ''; }}>Sposta in un progetto</button>
						<button type="button" class="link" onclick={() => (toDelete = n)}>Elimina</button>
					</span>
				</div>
			{/if}
		</article>
	{:else}
		<p class="empty">Nessuna nota.</p>
	{/each}
</div>
{#if toDelete}
	<ConfirmDialog title="Elimina nota" text="La nota verrà eliminata." onconfirm={remove} oncancel={() => (toDelete = null)} />
{/if}

<style>
	.add { margin-bottom: 14px; }
	.notes { display: grid; gap: 8px; }
	.note { padding: 10px 12px; }
	.note p { margin: 0 0 4px; white-space: pre-wrap; overflow-wrap: anywhere; }
	.by { font-size: 12px; color: var(--muted); display: flex; justify-content: space-between; gap: 8px; }
	.link { background: none; border: 0; color: var(--accent-strong); cursor: pointer; font: inherit; font-size: 12px; padding: 0 0 0 8px; }
	textarea { width: 100%; font: inherit; color: var(--text); background: var(--surface-2); border: 1px solid var(--border); border-radius: 8px; padding: 8px; margin-bottom: 6px; }
	select { font: inherit; color: var(--text); background: var(--surface-2); border: 1px solid var(--border); border-radius: 8px; padding: 4px 8px; }
	.empty { color: var(--muted); }
</style>
