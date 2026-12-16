const DAY = 86_400_000;
const days = (iso: string) => Date.parse(iso + 'T00:00:00Z') / DAY;

/** Data locale del browser come yyyy-MM-dd (non UTC). */
export function localToday(d = new Date()): string {
	const p = (n: number) => String(n).padStart(2, '0');
	return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`;
}

/** late = prima di oggi; soon = da oggi a oggi+3; far = oltre. */
export function dueState(due: string, today: string): 'late' | 'soon' | 'far' {
	const n = days(due) - days(today);
	return n < 0 ? 'late' : n <= 3 ? 'soon' : 'far';
}

export function formatDue(due: string, today: string): string {
	const n = days(due) - days(today);
	if (n === -1) return 'scaduto ieri';
	if (n < -1) return `scaduto da ${-n} giorni`;
	if (n === 0) return 'oggi';
	if (n === 1) return 'domani';
	if (n <= 14) return `tra ${n} giorni`;
	return new Date(due + 'T00:00:00').toLocaleDateString('it-IT', { day: 'numeric', month: 'short', year: 'numeric' });
}
