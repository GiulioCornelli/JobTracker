// Tipi delle risposte del core (record Java in core/src/main/java/jobtracker/core). UUID e date sono stringhe ISO.
export type Uuid = string;
export type IsoDate = string; // yyyy-MM-dd
export type IsoInstant = string;

export type ActorKind = 'USER' | 'AI';
export type Actor = { id: Uuid; name: string; kind: ActorKind };

export type ProjectStatus = 'IDEA' | 'IN_PROGRESS' | 'PAUSED' | 'DONE';
export type Priority = 'HIGH' | 'MEDIUM' | 'LOW';

export type Project = {
	id: Uuid;
	name: string;
	description: string;
	status: ProjectStatus;
	priority: Priority;
	dueDate: IsoDate | null;
	owner: Actor;
	createdBy: Actor;
	createdAt: IsoInstant;
	version: number;
};

/** GET /api/projects (panoramica) */
export type ProjectSummary = {
	id: Uuid;
	name: string;
	status: ProjectStatus;
	priority: Priority;
	doneObjectives: number;
	totalObjectives: number;
	percentDone: number;
	lastActivityAt: IsoInstant;
	stale: boolean;
	dueDate: IsoDate | null;
};

export type Objective = {
	id: Uuid;
	projectId: Uuid;
	title: string;
	description: string;
	priority: Priority;
	done: boolean;
	dueDate: IsoDate | null;
	author: Actor;
	createdAt: IsoInstant;
	version: number;
};

/** GET /api/objectives/due */
export type DueObjective = {
	objectiveId: Uuid;
	title: string;
	priority: Priority;
	dueDate: IsoDate;
	projectId: Uuid;
	projectName: string;
};

/** projectId nullo = nota generale (bacheca) */
export type Note = {
	id: Uuid;
	projectId: Uuid | null;
	text: string;
	author: Actor;
	createdAt: IsoInstant;
	version: number;
};

export type DocumentType = 'MARKDOWN' | 'LINK' | 'FILE';
export type FileStatus = 'PENDING' | 'READY';
export type ProjectDocument = {
	id: Uuid;
	projectId: Uuid;
	type: DocumentType;
	title: string;
	content: string | null; // null nelle liste
	url: string | null;
	author: Actor;
	createdAt: IsoInstant;
	version: number;
	fileSize: number | null;
	contentType: string | null;
	fileStatus: FileStatus | null;
};

export type Action =
	| 'PROJECT_CREATE' | 'PROJECT_EDIT' | 'PROJECT_DELETE'
	| 'OBJECTIVE_CREATE' | 'OBJECTIVE_TOGGLE' | 'OBJECTIVE_EDIT_OWN' | 'OBJECTIVE_EDIT_OTHERS' | 'OBJECTIVE_DELETE'
	| 'NOTE_CREATE' | 'NOTE_EDIT' | 'NOTE_DELETE'
	| 'DOCUMENT_CREATE' | 'DOCUMENT_EDIT' | 'DOCUMENT_DELETE' | 'FILE_UPLOAD';
export type PermissionLevel = 'ALLOWED' | 'ON_APPROVAL' | 'FORBIDDEN';
export type Permission = { action: Action; level: PermissionLevel };

export type ProposalStatus = 'PENDING' | 'APPROVED' | 'REJECTED' | 'SUPERSEDED';
/** before = stato al momento della proposta, after = comando proposto (JSON libero) */
export type Proposal = {
	id: Uuid;
	actor: Actor;
	action: Action;
	projectId: Uuid | null;
	targetType: string | null;
	targetId: Uuid | null;
	before: unknown;
	after: unknown;
	status: ProposalStatus;
	createdAt: IsoInstant;
};
/** POST /api/proposals/{id}/approve|reject */
export type Decision = { proposalId: Uuid; status: ProposalStatus; result: unknown };
/** corpo della 202 */
export type ProposalAccepted = { proposalId: Uuid; status: 'PENDING' };

export type HistoryEntry = {
	id: Uuid;
	actorId: Uuid;
	actor: Actor;
	approvedBy: Actor | null;
	action: Action;
	targetType: string | null;
	targetId: Uuid | null;
	before: unknown;
	after: unknown;
	createdAt: IsoInstant;
};

export type AiClient = { id: Uuid; name: string; tokenExpiresAt: IsoInstant | null; revoked: boolean };
/** il token si vede una volta sola */
export type AiClientToken = { id: Uuid; name: string; token: string; expiresAt: IsoInstant };

export type UploadTicket = {
	documentId: Uuid;
	uploadUrl: string;
	headers: Record<string, string>;
	expiresInSeconds: number;
};
export type DownloadTicket = { url: string; expiresInSeconds: number };
