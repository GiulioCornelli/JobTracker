export type Theme = 'dark' | 'light';
const KEY = 'jt.theme';

function load(): Theme {
	try {
		return localStorage.getItem(KEY) === 'light' ? 'light' : 'dark';
	} catch {
		return 'dark';
	}
}

let current = $state<Theme>(load());

function apply() {
	document.documentElement.dataset.theme = current;
	try {
		localStorage.setItem(KEY, current);
	} catch {
		/* storage non disponibile: il tema vale solo per la sessione */
	}
}

export const theme = {
	get current() {
		return current;
	},
	toggle() {
		current = current === 'dark' ? 'light' : 'dark';
		apply();
	}
};
