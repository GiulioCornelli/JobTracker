import type { Action } from '#lib/api/types.ts';

export const ACTION_LABEL: Record<Action, string> = {
	PROJECT_CREATE: 'Nuovo progetto',
	PROJECT_EDIT: 'Modifica del progetto',
	PROJECT_DELETE: 'Cancellazione progetto',
	OBJECTIVE_CREATE: 'Nuovo obiettivo',
	OBJECTIVE_TOGGLE: 'Stato di un obiettivo',
	OBJECTIVE_EDIT_OWN: 'Modifica dei propri obiettivi',
	OBJECTIVE_EDIT_OTHERS: 'Modifica degli obiettivi altrui',
	OBJECTIVE_DELETE: 'Cancellazione obiettivo',
	NOTE_CREATE: 'Nuova nota',
	NOTE_EDIT: 'Modifica nota',
	NOTE_DELETE: 'Cancellazione nota',
	DOCUMENT_CREATE: 'Nuovo documento',
	DOCUMENT_EDIT: 'Modifica documento',
	DOCUMENT_DELETE: 'Cancellazione documento',
	FILE_UPLOAD: 'Caricamento file'
};
