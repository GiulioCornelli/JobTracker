<script lang="ts">
	import { goto } from '$app/navigation';
	import ProjectForm from '#lib/components/ProjectForm.svelte';
</script>

<p class="crumb">Progetti / Nuovo</p>
<h1>Nuovo progetto</h1>
<p class="sub">Solo il nome è obbligatorio: il resto si può completare dopo.</p>
<ProjectForm ondone={(id) => goto(`/progetti/${id}`)} />

<style>
	.crumb, .sub { color: var(--muted); font-size: 13px; }
	.sub { margin: 4px 0 16px; }
</style>
