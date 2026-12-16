<script lang="ts">
	import { api, ApiError, ConflictError } from '#lib/api/client.ts';
	import type { Priority, Project, ProjectStatus } from '#lib/api/types.ts';
	import { PRIORITY_LABEL, STATUS_LABEL } from '#lib/home.ts';
	import ConflictBanner from './ConflictBanner.svelte';
	import ProposedToast from './ProposedToast.svelte';

	// project assente = nuovo progetto. ondone riceve l'id su cui andare.
	let { project, ondone, onreload }: { project?: Project; ondone: (id: string) => void; onreload?: () => void } = $props();

	// valori iniziali: il modulo parte da una copia, ricaricare = nuova istanza dal genitore
	/* svelte-ignore state_referenced_locally */
	let f = $state({
		name: project?.name ?? '', description: project?.description ?? '', status: (project?.status ?? 'IDEA') as ProjectStatus,
		priority: (project?.priority ?? 'MEDIUM') as Priority, dueDate: project?.dueDate ?? '', objectives: ''
	});
	let busy = $state(false);
	let conflict = $state(false);
	let proposed = $state(false);
	let error = $state('');
	// dopo la creazione il progetto esiste: non si ricrea mai
	let created = $state('');
	let failed = $state<string[]>([]);

	async function submit(e: SubmitEvent) {
		e.preventDefault();
		if (created) return;
		busy = true;
		error = '';
		conflict = false;
		proposed = false;
		try {
			const body = { name: f.name.trim(), description: f.description, status: f.status, priority: f.priority };
			const r = project
				? await api.send<Project>('PATCH', `/api/projects/${project.id}`, { ...body, version: project.version, dueDate: f.dueDate })
				: await api.send<Project>('POST', '/api/projects', { ...body, dueDate: f.dueDate || null });
			if (r.kind === 'proposed') {
				proposed = true;
				return;
			}
			const id = project ? project.id : r.data.id;
			if (!project) {
				created = id;
				for (const title of f.objectives.split('\n').map((t) => t.trim()).filter(Boolean)) {
					try {
						const o = await api.send('POST', `/api/projects/${id}/objectives`, { title, description: '', priority: 'MEDIUM', dueDate: null });
						if (o.kind !== 'done') failed.push(title);
					} catch {
						failed.push(title);
					}
				}
				if (failed.length) return;
			}
			ondone(id);
		} catch (err) {
			if (err instanceof ConflictError) conflict = true;
			else error = err instanceof ApiError ? err.message : 'Operazione non riuscita';
		} finally {
			busy = false;
		}
	}
</script>

{#if conflict}
	<ConflictBanner message="Il progetto è stato modificato mentre lo stavi modificando. Le tue modifiche non sono state salvate." onreload={() => onreload?.()} />
{/if}
{#if proposed}<ProposedToast />{/if}
{#if failed.length}
	<p class="error" role="alert">
		Progetto creato, ma questi obiettivi non sono stati creati: {failed.join(', ')}.
		<a href={`/progetti/${created}`}>Vai al progetto</a>
	</p>
{/if}
{#if error}<p class="error" role="alert">{error}</p>{/if}
<form class="card form" onsubmit={submit}>
	<label class="field">Nome<input bind:value={f.name} maxlength="200" required /></label>
	<label class="field">Descrizione<textarea bind:value={f.description} rows="4" maxlength="20000" placeholder="A cosa serve, perché lo fai… (Markdown)"></textarea></label>
	<div class="two">
		<label class="field">Stato
			<select bind:value={f.status}>{#each Object.entries(STATUS_LABEL) as [k, v] (k)}<option value={k}>{v}</option>{/each}</select>
		</label>
		<label class="field">Priorità
			<select bind:value={f.priority}>{#each Object.entries(PRIORITY_LABEL) as [k, v] (k)}<option value={k}>{v}</option>{/each}</select>
		</label>
	</div>
	<label class="field">Scadenza (facoltativa)<input type="date" bind:value={f.dueDate} style="max-width: 220px" /></label>
	{#if !project}
		<label class="field">Primi obiettivi (facoltativi, uno per riga)
			<textarea bind:value={f.objectives} rows="4" placeholder="Installare k3s sul server"></textarea>
		</label>
	{/if}
	<div class="bar">
		<a class="btn ghost" href={project ? `/progetti/${project.id}` : '/progetti'}>Annulla</a>
		<button class="btn" disabled={busy || !!created || !f.name.trim()}>{project ? 'Salva modifiche' : 'Crea progetto'}</button>
	</div>
</form>

<style>
	.form { padding: 20px; max-width: 720px; }
	.form :global(input), .form select, .form textarea { font: inherit; color: var(--text); background: var(--surface-2); border: 1px solid var(--border); border-radius: 8px; padding: 8px 10px; }
	.two { display: grid; grid-template-columns: 1fr 1fr; gap: 14px; }
	.bar { display: flex; justify-content: flex-end; gap: 8px; }
	.bar a { text-decoration: none; }
</style>
