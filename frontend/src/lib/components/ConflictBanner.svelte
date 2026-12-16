<script lang="ts">
	let { message, onreload }: { message: string; onreload: () => void } = $props();
</script>

<div class="conflict" role="alert">
	<span>{message}</span>
	<button type="button" class="btn ghost" onclick={onreload}>Ricarica e riapplica</button>
</div>

<style>
	.conflict { display: flex; justify-content: space-between; align-items: center; gap: 12px; padding: 12px 16px; margin-bottom: 14px; border-radius: 10px; border: 1px solid var(--warn); background: var(--surface-2); }
</style>
