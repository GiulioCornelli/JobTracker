<script lang="ts">
	import { api, ApiError } from '#lib/api/client.ts';
	import type { AiClient, AiClientToken } from '#lib/api/types.ts';
	import ConfirmDialog from './ConfirmDialog.svelte';

	let clients = $state<AiClient[]>([]);
	let name = $state('');
	// Il token resta solo qui, in memoria: niente storage, sparisce con la pagina.
	let shown = $state<AiClientToken | null>(null);
	let toRevoke = $state<AiClient | null>(null);
	let error = $state('');
	let copied = $state(false);

	async function load() {
		clients = await api.get<AiClient[]>('/api/ai-clients');
	}
	$effect(() => {
		load().catch(() => (error = 'Impossibile caricare i client'));
	});

	async function act(call: () => Promise<unknown>) {
		error = '';
		try {
			await call();
			await load();
		} catch (e) {
			error = e instanceof ApiError ? e.message : 'Operazione non riuscita';
		}
	}
	async function token(call: () => ReturnType<typeof api.send<AiClientToken>>) {
		await act(async () => {
			const r = await call();
			if (r.kind === 'done') {
				shown = r.data;
				copied = false;
			}
		});
	}
	const create = (e: SubmitEvent) => {
		e.preventDefault();
		const n = name.trim();
		name = '';
		return token(() => api.send<AiClientToken>('POST', '/api/ai-clients', { name: n }));
	};
	const rotate = (c: AiClient) => token(() => api.send<AiClientToken>('POST', `/api/ai-clients/${c.id}/token`));
	function revoke() {
		const c = toRevoke;
		toRevoke = null;
		if (c) return act(() => api.send('DELETE', `/api/ai-clients/${c.id}/token`));
	}
	async function copy() {
		await navigator.clipboard.writeText(shown!.token);
		copied = true;
	}
</script>

<section class="card panel" aria-label="Client AI">
	<h2>Client AI</h2>
	{#if error}<p class="error" role="alert">{error}</p>{/if}
	{#if shown}
		<div class="token" role="status">
			<p><strong>{shown.name}</strong>: copia il token adesso, non verrà più mostrato.</p>
			<code>{shown.token}</code>
			<button type="button" class="btn" onclick={copy}>{copied ? 'Copiato' : 'Copia'}</button>
			<button type="button" class="btn ghost" onclick={() => (shown = null)}>Chiudi</button>
		</div>
	{/if}
	<form onsubmit={create}>
		<input aria-label="Nome del client" bind:value={name} maxlength="100" required />
		<button class="btn" disabled={!name.trim()}>Crea client</button>
	</form>
	<ul>
		{#each clients as c (c.id)}
			<li>
				<span>{c.name} <small>{c.revoked ? 'revocato' : c.tokenExpiresAt ? `scade il ${new Date(c.tokenExpiresAt).toLocaleDateString('it-IT')}` : 'senza token'}</small></span>
				<span>
					<button type="button" class="btn ghost" onclick={() => rotate(c)}>Rigenera</button>
					{#if !c.revoked}<button type="button" class="btn ghost" onclick={() => (toRevoke = c)}>Revoca</button>{/if}
				</span>
			</li>
		{:else}
			<li class="empty">Nessun client.</li>
		{/each}
	</ul>
</section>
{#if toRevoke}
	<ConfirmDialog title="Revoca token" text="Il client {toRevoke.name} non potrà più accedere." confirmLabel="Revoca" onconfirm={revoke} oncancel={() => (toRevoke = null)} />
{/if}

<style>
	.panel { padding: 16px 18px; }
	form { display: flex; gap: 8px; margin-bottom: 10px; }
	input { flex: 1; font: inherit; color: var(--text); background: var(--surface-2); border: 1px solid var(--border); border-radius: 8px; padding: 6px 8px; }
	ul { list-style: none; margin: 0; padding: 0; }
	li { display: flex; justify-content: space-between; align-items: center; padding: 6px 0; border-top: 1px solid var(--border); }
	small, .empty { color: var(--muted); }
	.token { padding: 10px 12px; margin-bottom: 10px; border-radius: 8px; border: 1px solid var(--warn); background: var(--surface-2); }
	.token code { display: block; margin: 6px 0; overflow-wrap: anywhere; user-select: all; }
</style>
