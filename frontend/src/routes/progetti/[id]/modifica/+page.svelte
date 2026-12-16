<script lang="ts">
	import { goto } from '$app/navigation';
	import { page } from '$app/state';
	import { api, ApiError } from '#lib/api/client.ts';
	import type { Project } from '#lib/api/types.ts';
	import ProjectForm from '#lib/components/ProjectForm.svelte';
	import ConfirmDialog from '#lib/components/ConfirmDialog.svelte';
	import ProposedToast from '#lib/components/ProposedToast.svelte';

	const id = $derived(page.params.id);
	let project = $state<Project | null>(null);
	let error = $state('');
	let confirming = $state(false);
	let proposed = $state(false);
	let formKey = $state(0);

	async function load() {
		try {
			project = await api.get<Project>(`/api/projects/${id}`);
			formKey++;
		} catch {
			error = 'Impossibile caricare il progetto.';
		}
	}
	$effect(() => {
		void id;
		project = null;
		error = '';
		void load();
	});

	async function remove() {
		confirming = false;
		try {
			const r = await api.send('DELETE', `/api/projects/${id}?version=${project!.version}`);
			if (r.kind === 'proposed') proposed = true;
			else await goto('/progetti');
		} catch (e) {
			error = e instanceof ApiError ? e.message : 'Eliminazione non riuscita';
		}
	}
</script>

<p class="crumb">Progetti / {project?.name ?? ''} / Modifica</p>
<h1>Modifica progetto</h1>
{#if error}<p class="error" role="alert">{error}</p>{/if}
{#if project}
	<!-- nuova chiave = modulo ricreato con i valori e la versione ricaricati -->
	{#key formKey}
		<ProjectForm {project} ondone={(pid) => goto(`/progetti/${pid}`)} onreload={load} />
	{/key}
	<div class="card danger-zone">
		<span><b>Elimina progetto</b><br /><small>Cancella obiettivi, note, documenti e file. Non si può annullare.</small></span>
		<button class="btn danger" onclick={() => (confirming = true)}>Elimina…</button>
	</div>
	{#if proposed}<ProposedToast />{/if}
{/if}
{#if confirming}
	<ConfirmDialog title="Elimina progetto" text="Il progetto e tutto il suo contenuto verranno eliminati." onconfirm={remove} oncancel={() => (confirming = false)} />
{/if}

<style>
	.crumb { color: var(--muted); font-size: 13px; margin: 0 0 6px; }
	.danger-zone { max-width: 720px; margin-top: 20px; padding: 16px 20px; display: flex; justify-content: space-between; align-items: center; border-color: var(--danger); }
	.danger-zone small { color: var(--muted); }
	.danger { background: var(--danger); }
</style>
