const KEY = 'jt.duePopup.lastShown';

/** Una volta al giorno (data locale) e solo se ci sono scadenze. */
export const shouldShowPopup = (count: number, today: string): boolean =>
	count > 0 && localStorage.getItem(KEY) !== today;

export const markPopupShown = (today: string): void => localStorage.setItem(KEY, today);
