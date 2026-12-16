import adapter from '@sveltejs/adapter-static';
import { sveltekit } from '@sveltejs/kit/vite';
import { svelteTesting } from '@testing-library/svelte/vite';
import { defineConfig } from 'vitest/config';

export default defineConfig({
	plugins: [
		sveltekit({
			compilerOptions: {
				runes: ({ filename }) =>
					filename.split(/[/\\]/).includes('node_modules') ? undefined : true
			},
			// SPA: tutte le rotte cadono su index.html (nginx fa il fallback)
			adapter: adapter({ fallback: 'index.html' }),
			// Gli script inline di SvelteKit (avvio, dati) sono coperti da hash nel <meta> CSP del fallback.
			// Il resto (connect-src, img-src...) lo imposta nginx: vedi nginx/default.conf.template
			csp: {
				mode: 'hash',
				directives: { 'script-src': ['self'] }
			}
		}),
		svelteTesting()
	],
	server: { proxy: { '/api': 'http://localhost' } },
	test: {
		environment: 'jsdom',
		include: ['src/**/*.test.ts']
	}
});
