<script lang="ts">
	import type { Snippet } from 'svelte';
	import { page } from '$app/state';
	import { goto } from '$app/navigation';
	import { House, FolderKanban, Bell, StickyNote, Settings, Sun, Moon, LogOut } from '@lucide/svelte';
	import { theme } from '#lib/theme.svelte.ts';
	import DuePopup from '#lib/components/DuePopup.svelte';
	import { session, logout, refreshAttention } from '#lib/session.svelte.ts';

	let { children }: { children: Snippet } = $props();

	const items = [
		{ href: '/', label: 'Home', icon: House },
		{ href: '/progetti', label: 'Tutti i progetti', icon: FolderKanban },
		{ href: '/avvisi', label: 'Avvisi', icon: Bell },
		{ href: '/note', label: 'Note', icon: StickyNote },
		{ href: '/impostazioni', label: 'Impostazioni', icon: Settings }
	];

	const active = (href: string) =>
		href === '/' ? page.url.pathname === '/' : page.url.pathname.startsWith(href);

	// il numero si ricarica a ogni cambio di pagina
	$effect(() => {
		void page.url.pathname;
		refreshAttention();
	});

	async function exit() {
		await logout();
		await goto('/login');
	}
</script>

<div class="app">
	<aside class="side">
		<p class="brand"><i class="dot"></i> Job Tracker</p>
		<nav aria-label="Principale">
			{#each items as it (it.href)}
				<a href={it.href} class="nav" class:on={active(it.href)} aria-current={active(it.href) ? 'page' : undefined}>
					<it.icon size={18} aria-hidden="true" />
					<span class="label">{it.label}</span>
					{#if it.href === '/avvisi'}<span class="badge" aria-label="avvisi">{session.attention}</span>{/if}
				</a>
			{/each}
		</nav>
		<div class="foot">
			<button class="nav" onclick={() => theme.toggle()}>
				{#if theme.current === 'dark'}<Sun size={18} aria-hidden="true" />{:else}<Moon size={18} aria-hidden="true" />{/if}
				<span class="label">Tema {theme.current === 'dark' ? 'chiaro' : 'scuro'}</span>
			</button>
			<button class="nav" onclick={exit}>
				<LogOut size={18} aria-hidden="true" /><span class="label">Esci</span>
			</button>
		</div>
	</aside>
	<main class="main">{@render children()}</main>
	<DuePopup />
</div>

<style>
	.app { display: grid; grid-template-columns: 220px 1fr; min-height: 100vh; }
	.side {
		border-right: 1px solid var(--border); padding: 20px 14px; display: flex; flex-direction: column;
		gap: 4px; position: sticky; top: 0; height: 100vh;
	}
	nav { display: flex; flex-direction: column; gap: 2px; }
	.brand {
		font: 600 18px 'Source Serif 4 Variable', Georgia, serif; margin: 0 8px 18px;
		display: flex; gap: 8px; align-items: center;
	}
	.dot { width: 10px; height: 10px; border-radius: 3px; background: var(--accent); transform: rotate(45deg); }
	.nav {
		display: flex; gap: 10px; align-items: center; padding: 8px 10px; border-radius: 8px; color: var(--muted);
		text-decoration: none; background: none; border: 0; font: inherit; cursor: pointer; width: 100%; text-align: left;
	}
	.nav:hover { color: var(--text); }
	.nav.on { background: var(--surface); color: var(--text); box-shadow: var(--shadow); }
	.label { flex: 1; }
	.badge { background: var(--accent); color: #fff; border-radius: 999px; font-size: 11px; padding: 0 7px; line-height: 18px; }
	.foot { margin-top: auto; display: flex; flex-direction: column; gap: 2px; }
	.main { padding: 28px 34px; min-width: 0; }

	@media (max-width: 899px) {
		.app { grid-template-columns: 1fr; }
		.main { padding: 20px 16px 84px; }
		.side {
			position: fixed; top: auto; bottom: 0; left: 0; right: 0; height: auto; z-index: 50; flex-direction: row;
			padding: 6px 8px; border-right: 0; border-top: 1px solid var(--border); background: var(--surface);
			justify-content: space-around;
		}
		.brand { display: none; }
		/* visually hidden: il nome resta nell'albero di accessibilità */
		.label { position: absolute; width: 1px; height: 1px; overflow: hidden; clip-path: inset(50%); white-space: nowrap; }
		.foot { margin-top: 0; flex-direction: row; }
		nav { flex-direction: row; justify-content: space-around; flex: 1; }
		.nav { width: auto; justify-content: center; padding: 10px 14px; position: relative; }
		.badge { position: absolute; top: 2px; right: 2px; line-height: 16px; padding: 0 5px; }
	}
</style>
