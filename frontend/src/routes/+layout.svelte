<script lang="ts">
	import '../app.css';
	import type { Snippet } from 'svelte';
	import { page } from '$app/state';
	import AppShell from '#lib/components/AppShell.svelte';
	import { session, loadSession } from '#lib/session.svelte.ts';
	import { ApiError } from '#lib/api/client.ts';

	let { children }: { children: Snippet } = $props();
	const onLogin = $derived(page.url.pathname === '/login');
	let error = $state(false);

	async function load() {
		try {
			await loadSession();
		} catch (e) {
			// 401: il client API ha già rimandato a /login. Altri errori (core in avvio, rete): messaggio e "Riprova"
			if (!(e instanceof ApiError && e.status === 401)) error = true;
		}
	}

	// Protezione delle rotte: senza sessione il client API (401) rimanda a /login?next=...
	$effect(() => {
		if (!onLogin && !session.user && !error) load();
	});
</script>

<svelte:head><title>Job Tracker</title></svelte:head>

{#if onLogin}
	{@render children()}
{:else if error}
	<div class="err card" role="alert">
		<h1>Servizio non raggiungibile</h1>
		<p>Non riesco a contattare il server (potrebbe essere in avvio).</p>
		<button class="btn" onclick={() => (error = false)}>Riprova</button>
	</div>
{:else if session.user}
	<AppShell>{@render children()}</AppShell>
{/if}

<style>
	.err { max-width: 420px; margin: 20vh auto; padding: 28px; }
	.err p { color: var(--muted); }
</style>
