import { describe, expect, it } from 'vitest';
import { dueState, formatDue, localToday } from './dates.ts';

const T = '2026-12-16';
describe('dueState', () => {
	it('bordi', () => {
		expect(dueState('2026-12-15', T)).toBe('late');
		expect(dueState('2026-12-16', T)).toBe('soon');
		expect(dueState('2026-12-19', T)).toBe('soon');
		expect(dueState('2026-12-20', T)).toBe('far');
	});
	it('a cavallo di fine anno', () => {
		expect(dueState('2027-01-01', '2026-12-31')).toBe('soon');
		expect(dueState('2027-01-04', '2026-12-31')).toBe('far');
	});
});
describe('formatDue', () => {
	it('testi relativi', () => {
		expect(formatDue('2026-12-15', T)).toBe('scaduto ieri');
		expect(formatDue('2026-12-10', T)).toBe('scaduto da 6 giorni');
		expect(formatDue(T, T)).toBe('oggi');
		expect(formatDue('2026-12-17', T)).toBe('domani');
		expect(formatDue('2026-12-18', T)).toBe('tra 2 giorni');
		expect(formatDue('2026-12-25', T)).toBe('tra 9 giorni');
	});
	it('oltre 14 giorni: data breve', () => {
		expect(formatDue('2027-02-03', T)).toMatch(/3/);
		expect(formatDue('2027-02-03', T)).not.toMatch(/tra/);
	});
});
describe('localToday', () => {
	it('data locale, non UTC', () => {
		expect(localToday(new Date(2026, 11, 16, 23, 59))).toBe('2026-12-16');
		expect(localToday(new Date(2026, 0, 2, 0, 1))).toBe('2026-01-02');
	});
});
