// File esterno (non inline) per rispettare la CSP: applica il tema prima del primo disegno.
try {
	document.documentElement.dataset.theme = localStorage.getItem('jt.theme') === 'light' ? 'light' : 'dark';
} catch {
	/* localStorage non disponibile: resta il tema scuro di default */
}
