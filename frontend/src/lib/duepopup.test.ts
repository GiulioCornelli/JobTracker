import { beforeEach, describe, expect, it } from 'vitest';
import { shouldShowPopup, markPopupShown } from './duepopup.ts';

beforeEach(() => localStorage.clear());
describe('regola popup', () => {
	it('mostrato solo con scadenze e non due volte nello stesso giorno', () => {
		expect(shouldShowPopup(0, '2026-12-16')).toBe(false);
		expect(shouldShowPopup(2, '2026-12-16')).toBe(true);
		markPopupShown('2026-12-16');
		expect(shouldShowPopup(2, '2026-12-16')).toBe(false);
		expect(shouldShowPopup(2, '2026-12-17')).toBe(true);
	});
});
