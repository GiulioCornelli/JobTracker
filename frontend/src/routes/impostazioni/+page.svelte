<script lang="ts">
	import PermissionTable from '#lib/components/PermissionTable.svelte';
	import AiClients from '#lib/components/AiClients.svelte';
	import { theme } from '#lib/theme.svelte.ts';
</script>

<h1>Impostazioni</h1>
<section class="card panel" aria-label="Tema">
	<h2>Tema</h2>
	<button type="button" class="btn ghost" onclick={() => theme.toggle()}>
		Passa al tema {theme.current === 'dark' ? 'chiaro' : 'scuro'}
	</button>
</section>
<PermissionTable />
<AiClients />

<style>
	.panel { padding: 16px 18px; }
	:global(main section.card) { margin-bottom: 16px; }
</style>
