<script lang="ts">
	import '../app.css';
	import type { Snippet } from 'svelte';
	import { page } from '$app/state';
	import AppShell from '../lib/components/AppShell.svelte';
	import { session, loadSession } from '../lib/session.svelte';

	let { children }: { children: Snippet } = $props();
	const onLogin = $derived(page.url.pathname === '/login');

	// Protezione delle rotte: senza sessione il client API (401) rimanda a /login?next=...
	$effect(() => {
		if (!onLogin && !session.user) loadSession().catch(() => {});
	});
</script>

<svelte:head><title>Job Tracker</title></svelte:head>

{#if onLogin}
	{@render children()}
{:else if session.user}
	<AppShell>{@render children()}</AppShell>
{/if}
