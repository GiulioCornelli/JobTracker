import { expect, request, test, type Page } from '@playwright/test';

const user = process.env.E2E_USER;
const password = process.env.E2E_PASSWORD;
test.skip(!user || !password, 'Imposta E2E_USER e E2E_PASSWORD per eseguire i test e2e');

// Errori di Content Security Policy visti in console
function watchCsp(page: Page): string[] {
	const bad: string[] = [];
	page.on('console', (m) => {
		const t = m.text();
		if (t.includes('Content Security Policy') || t.includes('Refused to')) bad.push(t);
	});
	return bad;
}

async function login(page: Page) {
	await page.goto('/login');
	await page.getByLabel('Nome utente').fill(user!);
	await page.getByLabel('Password').fill(password!);
	await page.getByRole('button', { name: 'Accedi' }).click();
	await expect(page).not.toHaveURL(/\/login/);
}

const noOverflow = (page: Page) =>
	page.evaluate(() => document.scrollingElement!.scrollWidth <= window.innerWidth);

// Pulizia via API con un contesto nuovo (funziona anche se il test ha chiuso pagina e contesto)
async function cleanup(baseURL: string | undefined, match: (name: string) => boolean) {
	const api = await request.newContext({ baseURL });
	try {
		const l = await api.post('/api/auth/login', { data: { username: user!, password: password! } });
		if (!l.ok()) return;
		const { cookies } = await api.storageState();
		const xsrf = cookies.find((c) => c.name === 'XSRF-TOKEN')?.value;
		const headers = xsrf ? { 'X-XSRF-TOKEN': decodeURIComponent(xsrf) } : undefined;
		const list = await api.get('/api/projects');
		if (!list.ok()) return;
		for (const s of (await list.json()) as { id: string; name: string }[]) {
			if (!match(s.name)) continue;
			const p = await api.get(`/api/projects/${s.id}`);
			if (!p.ok()) continue;
			const { version } = await p.json();
			await api.delete(`/api/projects/${s.id}?version=${version}`, { headers });
		}
	} finally {
		await api.dispose();
	}
}

const PREFIX = 'E2E ';
const name = `${PREFIX}${Date.now()}`;

test.beforeAll(({}, info) => cleanup(info.project.use.baseURL, (n) => n.startsWith(PREFIX)));
test.afterEach(({}, info) => cleanup(info.project.use.baseURL, (n) => n === name));

test('percorso completo', async ({ page }, info) => {
	test.setTimeout(90_000);
	const csp = watchCsp(page);
	let id = '';
	await login(page);
	{
		await page.goto('/progetti/nuovo');
		await page.getByLabel('Nome', { exact: true }).fill(name);
		await page.getByLabel(/Primi obiettivi/).fill('Primo obiettivo\nSecondo obiettivo');
		await page.getByRole('button', { name: 'Crea progetto' }).click();
		await expect(page.getByRole('heading', { level: 1, name })).toBeVisible();
		id = page.url().split('/progetti/')[1].split(/[/?#]/)[0];

		if (info.project.name === 'telefono') {
			// home e progetto senza overflow orizzontale; navigazione usabile
			await expect(page.getByRole('region', { name: 'Obiettivi' })).toBeVisible();
			expect(await noOverflow(page)).toBe(true);
			await page.goto('/');
			await expect(page.getByRole('navigation', { name: 'Principale' })).toBeVisible();
			expect(await noOverflow(page)).toBe(true);
			// le etichette sono nascoste sul telefono: si naviga per href
			await page.locator('nav[aria-label="Principale"] a[href="/progetti"]').click();
			await expect(page).toHaveURL(/\/progetti$/);
		} else {
			// obiettivi e spunta
			const obiettivi = page.getByRole('region', { name: 'Obiettivi' });
			await expect(obiettivi.getByRole('checkbox')).toHaveCount(2);
			await obiettivi.getByRole('checkbox', { name: 'Primo obiettivo', exact: true }).check();
			await expect(page.getByText('1 di 2 obiettivi raggiunti')).toBeVisible();

			// nota in bacheca
			const bacheca = page.getByRole('region', { name: 'Bacheca' });
			await bacheca.getByRole('button', { name: '+ nota' }).click();
			await bacheca.getByLabel('Testo della nota').fill('Nota di prova e2e');
			await bacheca.getByRole('button', { name: 'Aggiungi nota' }).click();
			await expect(bacheca.getByText('Nota di prova e2e')).toBeVisible();

			// carica e scarica un file di testo
			const contenuto = `contenuto e2e ${Date.now()}`;
			await page.locator('input[type=file]').setInputFiles({
				name: 'prova-e2e.txt', mimeType: 'text/plain', buffer: Buffer.from(contenuto)
			});
			const link = page.getByRole('button', { name: 'prova-e2e.txt', exact: true });
			await expect(link).toBeVisible();
			// l'app apre l'URL firmato con window.open: lo prendo dalla risposta e lo scarico direttamente
			const [ticket] = await Promise.all([
				page.waitForResponse((r) => r.url().includes('/download-url')),
				link.click()
			]);
			const { url } = await ticket.json();
			// fetch dal browser: Node non risolve *.localhost
			const text = await page.evaluate(async (u) => {
				const r = await fetch(u);
				if (!r.ok) throw new Error(String(r.status));
				return r.text();
			}, url);
			expect(text).toBe(contenuto);
			for (const p of page.context().pages()) if (p !== page) await p.close();

			// elimina il progetto dalla UI
			await page.goto(`/progetti/${id}/modifica`);
			await page.getByRole('button', { name: 'Elimina…', exact: true }).click();
			await page.getByRole('dialog').getByRole('button', { name: 'Elimina', exact: true }).click();
			await expect(page).not.toHaveURL(/modifica/);
			await page.goto(`/progetti/${id}`);
			await expect(page.getByRole('heading', { level: 1, name })).toHaveCount(0);

			// logout
			await page.getByRole('button', { name: 'Esci', exact: true }).click();
			await expect(page).toHaveURL(/\/login/);
		}
	}
	expect(csp).toEqual([]);
});
