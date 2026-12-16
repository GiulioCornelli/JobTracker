import { describe, expect, it } from 'vitest';
import { renderMarkdown } from './markdown.ts';

describe('renderMarkdown', () => {
	it('toglie <script> e tiene il Markdown', () => {
		const h = renderMarkdown('<script>alert(1)</script>**ok**');
		expect(h).not.toContain('<script');
		expect(h).toContain('<strong>ok</strong>');
	});
	it('toglie onerror dalle immagini', () => {
		expect(renderMarkdown('<img src=x onerror=alert(1)>')).not.toContain('onerror');
	});
	it('non produce href javascript:', () => {
		expect(renderMarkdown('[x](javascript:alert(1))').toLowerCase()).not.toContain('javascript:');
	});
	it('i link esterni hanno rel e target', () => {
		const h = renderMarkdown('[x](https://example.com)');
		expect(h).toContain('rel="noopener noreferrer"');
		expect(h).toContain('target="_blank"');
	});
	it('toglie style e form/input', () => {
		const h = renderMarkdown('<style>body{display:none}</style>\n\n<form><input type=password></form>');
		expect(h).not.toMatch(/<(style|form|input|button|textarea|select)/);
	});
});
