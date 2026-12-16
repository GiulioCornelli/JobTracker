import { defineConfig, devices } from '@playwright/test';

// Contro lo stack di sviluppo già avviato (docker compose): niente webServer.
export default defineConfig({
	testDir: 'e2e',
	workers: 1, // i test creano dati reali
	reporter: 'list',
	outputDir: 'test-results',
	use: { baseURL: process.env.E2E_BASE_URL ?? 'http://localhost', trace: 'retain-on-failure' },
	projects: [
		{ name: 'desktop', use: { ...devices['Desktop Chrome'] } },
		{ name: 'telefono', use: { ...devices['Desktop Chrome'], viewport: { width: 390, height: 844 } } }
	]
});
