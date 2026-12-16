<script lang="ts">
	let { title, text, confirmLabel = 'Elimina', onconfirm, oncancel }: {
		title: string; text: string; confirmLabel?: string; onconfirm: () => void; oncancel: () => void;
	} = $props();
	let dlg: HTMLDialogElement | undefined = $state();
	$effect(() => {
		if (dlg && !dlg.open) dlg.showModal();
	});
</script>

<dialog bind:this={dlg} class="card" aria-labelledby="cd-t" onclose={oncancel}>
	<h2 id="cd-t">{title}</h2>
	<p>{text}</p>
	<div class="act">
		<button type="button" class="btn ghost" onclick={() => dlg?.close()}>Annulla</button>
		<button type="button" class="btn danger" onclick={onconfirm}>{confirmLabel}</button>
	</div>
</dialog>

<style>
	dialog { color: var(--text); padding: 22px; width: min(420px, calc(100vw - 32px)); }
	dialog::backdrop { background: rgba(0, 0, 0, 0.55); }
	.act { display: flex; justify-content: flex-end; gap: 8px; margin-top: 16px; }
	.danger { background: var(--danger); }
</style>
