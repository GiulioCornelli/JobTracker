import { describe, expect, it } from 'vitest';
import { safeNext } from './safe-next';

const O = 'http://localhost';
describe('safeNext', () => {
	it('accetta percorsi interni con query', () => {
		expect(safeNext('/progetti/abc?x=1&y=2', O)).toBe('/progetti/abc?x=1&y=2');
	});
	it.each([null, '', 'https://evil.com', '//evil.com', '/\\evil.com', '/\t/evil.com', '/login', '/login?next=/', 'javascript:alert(1)'])(
		'scarta %j',
		(raw) => expect(safeNext(raw, O)).toBe('/')
	);
});
