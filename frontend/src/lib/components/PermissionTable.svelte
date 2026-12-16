<script lang="ts">
	import { api, ApiError } from '#lib/api/client.ts';
	import type { Permission, PermissionLevel } from '#lib/api/types.ts';
	import { ACTION_LABEL } from '#lib/actions.ts';

	const LEVELS: [PermissionLevel, string][] = [
		['ALLOWED', 'Permesso'],
		['ON_APPROVAL', 'Su approvazione'],
		['FORBIDDEN', 'Vietato']
	];
	let perms = $state<Permission[]>([]);
	let error = $state('');

	$effect(() => {
		api.get<Permission[]>('/api/permissions').then((p) => (perms = p), () => (error = 'Impossibile caricare i permessi'));
	});

	async function setLevel(p: Permission, level: PermissionLevel) {
		error = '';
		try {
			await api.send('PUT', `/api/permissions/${p.action}`, { level });
			p.level = level;
		} catch (e) {
			error = e instanceof ApiError ? e.message : 'Operazione non riuscita';
		}
	}
</script>

<section class="card panel" aria-label="Permessi delle AI">
	<h2>Permessi delle AI</h2>
	{#if error}<p class="error" role="alert">{error}</p>{/if}
	<table>
		<tbody>
			{#each perms as p (p.action)}
				<tr>
					<th scope="row"><label for="perm-{p.action}">{ACTION_LABEL[p.action] ?? p.action}</label></th>
					<td>
						<select id="perm-{p.action}" value={p.level} onchange={(e) => setLevel(p, e.currentTarget.value as PermissionLevel)}>
							{#each LEVELS as [v, l] (v)}<option value={v}>{l}</option>{/each}
						</select>
					</td>
				</tr>
			{/each}
		</tbody>
	</table>
</section>

<style>
	.panel { padding: 16px 18px; }
	table { width: 100%; border-collapse: collapse; }
	th { text-align: left; font-weight: 400; padding: 6px 0; }
	td { text-align: right; }
	tr + tr { border-top: 1px solid var(--border); }
	select { font: inherit; color: var(--text); background: var(--surface-2); border: 1px solid var(--border); border-radius: 8px; padding: 4px 8px; }
</style>
