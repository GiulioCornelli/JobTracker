<script lang="ts">
	import { goto } from '$app/navigation';
	import { page } from '$app/state';
	import { api, ApiError } from '#lib/api/client.ts';
	import { safeNext } from '#lib/safe-next.ts';
	import { loadSession } from '#lib/session.svelte.ts';

	let username = $state('');
	let password = $state('');
	let error = $state('');
	let busy = $state(false);

	const target = () => safeNext(page.url.searchParams.get('next'), location.origin);

	async function submit(e: SubmitEvent) {
		e.preventDefault();
		busy = true;
		error = '';
		try {
			await api.send('POST', '/api/auth/login', { username, password });
			await loadSession();
			// goto rifiuta i percorsi senza rotta: il login è riuscito, si va alla home
			await goto(target()).catch(() => goto('/'));
		} catch (err) {
			error = err instanceof ApiError && err.status === 401 ? 'Nome utente o password errati.' : 'Accesso non riuscito, riprova.';
		} finally {
			busy = false;
		}
	}
</script>

<svelte:head><title>Accedi · Job Tracker</title></svelte:head>

<div class="wrap">
	<form class="card" onsubmit={submit}>
		<h1>Job Tracker</h1>
		<p class="sub">Accedi per continuare.</p>
		<label class="field">Nome utente
			<input bind:value={username} autocomplete="username" required />
		</label>
		<label class="field">Password
			<input type="password" bind:value={password} autocomplete="current-password" required />
		</label>
		{#if error}<p class="error" role="alert">{error}</p>{/if}
		<button class="btn" disabled={busy}>Accedi</button>
	</form>
</div>

<style>
	.wrap { min-height: 100vh; display: grid; place-items: center; padding: 16px; }
	form { width: 100%; max-width: 360px; padding: 28px; display: flex; flex-direction: column; }
	.sub { color: var(--muted); margin: 4px 0 20px; }
</style>
