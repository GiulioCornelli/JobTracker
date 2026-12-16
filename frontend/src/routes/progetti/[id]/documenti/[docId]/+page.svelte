<script lang="ts">
	import { page } from '$app/state';
	import { api, ApiError, ConflictError } from '#lib/api/client.ts';
	import type { ProjectDocument } from '#lib/api/types.ts';
	import { renderMarkdown } from '#lib/markdown.ts';
	import ConflictBanner from '#lib/components/ConflictBanner.svelte';
	import ProposedToast from '#lib/components/ProposedToast.svelte';

	const id = $derived(page.params.id);
	const docId = $derived(page.params.docId);
	let doc = $state<ProjectDocument | null>(null);
	let editing = $state(false);
	let title = $state('');
	let content = $state('');
	let error = $state('');
	let conflict = $state(false);
	let proposed = $state(false);

	async function load() {
		conflict = false;
		error = '';
		try {
			doc = await api.get<ProjectDocument>(`/api/projects/${id}/documents/${docId}`);
			// in modifica (dopo un 409) la bozza dell'utente non si butta: si aggiorna solo la versione
			if (!editing) {
				title = doc.title;
				content = doc.content ?? '';
			}
		} catch (e) {
			error = e instanceof ApiError && e.status === 404 ? 'Documento non trovato.' : 'Impossibile caricare il documento.';
		}
	}
	$effect(() => {
		void id;
		void docId;
		doc = null;
		editing = false;
		void load();
	});

	async function save(e: SubmitEvent) {
		e.preventDefault();
		error = '';
		proposed = conflict = false;
		try {
			const r = await api.send<ProjectDocument>('PATCH', `/api/projects/${id}/documents/${docId}`, { version: doc!.version, title: title.trim(), content });
			if (r.kind === 'proposed') proposed = true;
			else {
				doc = r.data;
				editing = false;
			}
		} catch (e) {
			if (e instanceof ConflictError) conflict = true;
			else error = e instanceof ApiError ? e.message : 'Salvataggio non riuscito';
		}
	}
</script>

<p class="crumb"><a href={`/progetti/${id}`}>Progetto</a> / Documento</p>
{#if error}<p class="error" role="alert">{error}</p>{/if}
{#if conflict}<ConflictBanner message="Il documento è stato modificato mentre lo stavi modificando. Il tuo testo è ancora nell'editor: ricarica per aggiornare la versione, controlla e salva di nuovo." onreload={load} />{/if}
{#if proposed}<ProposedToast />{/if}
{#if doc}
	{#if doc.type !== 'MARKDOWN'}
		<h1>{doc.title}</h1>
		<p>Questo documento non è una pagina Markdown.</p>
	{:else if editing}
		<form onsubmit={save}>
			<input aria-label="Titolo" bind:value={title} maxlength="200" required />
			<div class="split">
				<textarea aria-label="Contenuto Markdown" bind:value={content} rows="20" maxlength="1000000"></textarea>
				<div class="card preview" aria-label="Anteprima"><!-- eslint-disable-next-line svelte/no-at-html-tags -->{@html renderMarkdown(content)}</div>
			</div>
			<button class="btn" disabled={!title.trim()}>Salva</button>
			<button type="button" class="btn ghost" onclick={() => { editing = false; title = doc!.title; content = doc!.content ?? ''; }}>Annulla</button>
		</form>
	{:else}
		<div class="head"><h1>{doc.title}</h1><button class="btn ghost" onclick={() => (editing = true)}>Modifica</button></div>
		<article class="card preview"><!-- eslint-disable-next-line svelte/no-at-html-tags -->{@html renderMarkdown(doc.content ?? '')}</article>
	{/if}
{/if}

<style>
	.crumb { color: var(--muted); font-size: 12px; margin: 0 0 6px; }
	.head { display: flex; justify-content: space-between; align-items: flex-start; gap: 20px; }
	form { display: grid; gap: 10px; }
	input { font: inherit; font-size: 20px; color: var(--text); background: var(--surface-2); border: 1px solid var(--border); border-radius: 8px; padding: 8px; }
	.split { display: grid; grid-template-columns: 1fr 1fr; gap: 14px; }
	textarea { width: 100%; font: 13px/1.5 ui-monospace, monospace; color: var(--text); background: var(--surface-2); border: 1px solid var(--border); border-radius: 8px; padding: 10px; }
	.preview { padding: 16px 20px; overflow-wrap: anywhere; }
	@media (max-width: 700px) { .split { grid-template-columns: 1fr; } }
</style>
