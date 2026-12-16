<script lang="ts">
	import { goto } from '$app/navigation';
	import { api, ApiError, ConflictError } from '#lib/api/client.ts';
	import type { DocumentType, DownloadTicket, ProjectDocument } from '#lib/api/types.ts';
	import { uploadFile } from '#lib/upload.ts';
	import ProposedToast from './ProposedToast.svelte';
	import ConfirmDialog from './ConfirmDialog.svelte';
	import ConflictBanner from './ConflictBanner.svelte';

	let { projectId }: { projectId: string } = $props();
	const base = $derived(`/api/projects/${projectId}/documents`);
	type Filter = 'ALL' | DocumentType;
	const FILTERS: [Filter, string][] = [['ALL', 'Tutti'], ['MARKDOWN', 'Pagine'], ['LINK', 'Link'], ['FILE', 'File']];

	let docs = $state<ProjectDocument[]>([]);
	let filter = $state<Filter>('ALL');
	let error = $state('');
	let proposed = $state(false);
	let conflict = $state(false);
	let toDelete = $state<ProjectDocument | null>(null);
	let adding = $state<'' | 'page' | 'link'>('');
	let title = $state('');
	let url = $state('');
	let progress = $state<number | null>(null);
	let over = $state(false);
	let fileInput: HTMLInputElement | undefined = $state();

	const shown = $derived(docs.filter((d) => filter === 'ALL' || d.type === filter));

	async function load() {
		conflict = false;
		try {
			docs = await api.get<ProjectDocument[]>(base);
		} catch {
			error = 'Impossibile caricare i documenti.';
		}
	}
	$effect(() => {
		void projectId;
		docs = [];
		void load();
	});

	function validUrl(s: string): boolean {
		try {
			return ['http:', 'https:'].includes(new URL(s).protocol);
		} catch {
			return false;
		}
	}

	async function guard<T>(call: () => Promise<{ kind: 'done'; data: T } | { kind: 'proposed' }>): Promise<{ data: T } | null> {
		error = '';
		proposed = conflict = false;
		try {
			const r = await call();
			if (r.kind === 'proposed') {
				proposed = true;
				return null;
			}
			return r;
		} catch (e) {
			if (e instanceof ConflictError) conflict = true;
			else error = e instanceof Error ? e.message : 'Operazione non riuscita';
			return null;
		}
	}

	async function create(e: SubmitEvent) {
		e.preventDefault();
		const page = adding === 'page';
		const body = page ? { type: 'MARKDOWN', title: title.trim(), content: '' } : { type: 'LINK', title: title.trim(), url: url.trim() };
		if (!page && !validUrl(url.trim())) {
			error = 'Il link deve iniziare con http:// o https://';
			return;
		}
		const r = await guard(() => api.send<ProjectDocument>('POST', base, body));
		if (!r) return;
		title = url = '';
		adding = '';
		if (page) await goto(`/progetti/${projectId}/documenti/${r.data.id}`);
		else docs = [r.data, ...docs];
	}

	async function upload(files: FileList | File[]) {
		for (const f of files) {
			progress = 0;
			const r = await guard(() => uploadFile(projectId, f, (p) => (progress = p)));
			progress = null;
			if (r) docs = [r.data, ...docs];
		}
	}

	async function download(d: ProjectDocument) {
		try {
			const t = await api.get<DownloadTicket>(`/api/projects/${projectId}/files/${d.id}/download-url`);
			window.open(t.url, '_blank', 'noopener,noreferrer');
		} catch (e) {
			error = e instanceof ApiError ? e.message : 'Download non riuscito';
		}
	}

	async function remove() {
		const d = toDelete;
		toDelete = null;
		if (d && (await guard(() => api.send('DELETE', `${base}/${d.id}?version=${d.version}`)))) docs = docs.filter((x) => x.id !== d.id);
	}

	function size(n: number | null): string {
		if (n == null) return '';
		return n < 1024 ** 2 ? `${Math.max(1, Math.round(n / 1024))} KB` : n < 1024 ** 3 ? `${(n / 1024 ** 2).toFixed(1)} MB` : `${(n / 1024 ** 3).toFixed(1)} GB`;
	}
</script>

<section class="card panel" aria-label="Documenti">
	<h3>
		Documenti
		<span>
			<button type="button" class="link" onclick={() => (adding = adding === 'page' ? '' : 'page')}>+ pagina</button>
			<button type="button" class="link" onclick={() => (adding = adding === 'link' ? '' : 'link')}>+ link</button>
		</span>
	</h3>
	<div class="filters" role="tablist" aria-label="Tipo di documento">
		{#each FILTERS as [f, label] (f)}
			<button type="button" role="tab" aria-selected={filter === f} class:on={filter === f} onclick={() => (filter = f)}>{label}</button>
		{/each}
	</div>
	{#if conflict}<ConflictBanner message="Il documento è cambiato nel frattempo. L'operazione non è stata eseguita." onreload={load} />{/if}
	{#if proposed}<ProposedToast />{/if}
	{#if error}<p class="error" role="alert">{error}</p>{/if}
	{#if adding}
		<form onsubmit={create}>
			<input aria-label="Titolo" bind:value={title} maxlength="200" placeholder="Titolo" required />
			{#if adding === 'link'}<input aria-label="Indirizzo" type="url" bind:value={url} maxlength="2048" placeholder="https://…" required />{/if}
			<button class="btn" disabled={!title.trim()}>{adding === 'page' ? 'Crea pagina' : 'Aggiungi link'}</button>
		</form>
	{/if}
	<ul>
		{#each shown as d (d.id)}
			<li class="card item">
				<span class="kind">{d.type === 'MARKDOWN' ? 'Pagina' : d.type === 'LINK' ? 'Link' : 'File'}</span>
				<span class="name">
					{#if d.type === 'MARKDOWN'}
						<a href={`/progetti/${projectId}/documenti/${d.id}`}>{d.title}</a>
					{:else if d.type === 'LINK' && d.url && validUrl(d.url)}
						<a href={d.url} target="_blank" rel="noopener noreferrer">{d.title}</a>
					{:else if d.type === 'FILE' && d.fileStatus === 'READY'}
						<button type="button" class="link" onclick={() => download(d)}>{d.title}</button>
						<small>{size(d.fileSize)}</small>
					{:else}
						{d.title}{#if d.type === 'FILE'} <small>(in caricamento)</small>{/if}
					{/if}
				</span>
				<button type="button" class="link" aria-label={`Elimina ${d.title}`} onclick={() => (toDelete = d)}>Elimina</button>
			</li>
		{:else}
			<li class="empty">Nessun documento.</li>
		{/each}
	</ul>
	<div
		class="drop"
		class:over
		role="group"
		aria-label="Area di caricamento file"
		ondragover={(e) => { e.preventDefault(); over = true; }}
		ondragleave={() => (over = false)}
		ondrop={(e) => { e.preventDefault(); over = false; if (e.dataTransfer?.files.length) void upload(e.dataTransfer.files); }}
	>
		{#if progress !== null}
			<progress aria-label="Avanzamento caricamento" value={progress} max="1"></progress>
		{:else}
			Trascina qui un file oppure
			<button type="button" class="link" onclick={() => fileInput?.click()}>scegli</button>
			<input bind:this={fileInput} type="file" hidden onchange={(e) => { const i = e.currentTarget; if (i.files?.length) void upload([...i.files]); i.value = ''; }} />
		{/if}
	</div>
</section>
{#if toDelete}
	<ConfirmDialog title="Elimina documento" text={`«${toDelete.title}» verrà eliminato.`} onconfirm={remove} oncancel={() => (toDelete = null)} />
{/if}

<style>
	.panel { padding: 16px 18px; }
	h3 { display: flex; justify-content: space-between; margin-bottom: 10px; }
	.filters { display: flex; gap: 6px; margin-bottom: 10px; }
	.filters button { font: inherit; font-size: 12px; border: 0; border-radius: 7px; padding: 3px 9px; background: none; color: var(--muted); cursor: pointer; }
	.filters button.on { background: var(--surface-2); color: var(--text); }
	ul { list-style: none; margin: 0; padding: 0; display: grid; gap: 8px; }
	.item { display: flex; align-items: center; gap: 10px; padding: 8px 12px; box-shadow: none; }
	.kind { font-size: 11px; color: var(--muted); background: var(--surface-2); border-radius: 999px; padding: 1px 8px; }
	.name { flex: 1; overflow-wrap: anywhere; }
	.name a { color: var(--text); }
	small { color: var(--muted); }
	.link { background: none; border: 0; color: var(--accent-strong); cursor: pointer; font: inherit; font-size: 12px; padding: 0; }
	.name .link { font-size: inherit; color: var(--text); text-decoration: underline; }
	form { display: grid; gap: 6px; margin-bottom: 10px; }
	input:not([type='file']) { font: inherit; color: var(--text); background: var(--surface-2); border: 1px solid var(--border); border-radius: 8px; padding: 8px; }
	.drop { margin-top: 12px; padding: 14px; text-align: center; font-size: 13px; color: var(--muted); border: 1px dashed var(--border); border-radius: 10px; }
	.drop.over { border-color: var(--accent); background: var(--accent-soft); }
	progress { width: 100%; }
	.link:focus-visible { outline: 2px solid var(--accent); outline-offset: 2px; border-radius: 3px; }
	.empty { color: var(--muted); }
</style>
