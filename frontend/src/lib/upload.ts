import { api, type Mutation } from '#lib/api/client.ts';
import type { ProjectDocument, UploadTicket } from '#lib/api/types.ts';

// stessi limiti del core (FileController)
export const MAX_FILE_NAME = 200;
export const MAX_FILE_SIZE = 5_368_709_120;

function put(url: string, headers: Record<string, string>, file: File, onProgress?: (f: number) => void): Promise<void> {
	return new Promise((resolve, reject) => {
		// XHR e non fetch (avanzamento); diretto a Garage: niente cookie né CSRF, solo gli header firmati
		const xhr = new XMLHttpRequest();
		xhr.open('PUT', url);
		// il browser imposta da sé content-length e host (vietati a setRequestHeader)
		for (const [k, v] of Object.entries(headers)) if (!['content-length', 'host'].includes(k.toLowerCase())) xhr.setRequestHeader(k, v);
		xhr.upload.onprogress = (e) => e.lengthComputable && onProgress?.(e.loaded / e.total);
		xhr.onload = () => (xhr.status >= 200 && xhr.status < 300 ? resolve() : reject(new Error(`Caricamento rifiutato (${xhr.status})`)));
		xhr.onerror = () => reject(new Error('Caricamento non riuscito'));
		xhr.send(file);
	});
}

/** Richiesta, PUT firmato, conferma. Una 202 sulla richiesta = proposta: nulla viene caricato. */
export async function uploadFile(projectId: string, file: File, onProgress?: (fraction: number) => void): Promise<Mutation<ProjectDocument>> {
	if (file.name.length > MAX_FILE_NAME) throw new Error(`Il nome del file supera ${MAX_FILE_NAME} caratteri`);
	if (file.size > MAX_FILE_SIZE) throw new Error('Il file supera il limite di 5 GiB');
	if (file.size === 0) throw new Error('Il file è vuoto');
	const base = `/api/projects/${projectId}/files`;
	const t = await api.send<UploadTicket>('POST', base, {
		fileName: file.name,
		size: file.size,
		contentType: file.type || 'application/octet-stream'
	});
	if (t.kind === 'proposed') return t;
	await put(t.data.uploadUrl, t.data.headers, file, onProgress);
	return api.send<ProjectDocument>('POST', `${base}/${t.data.documentId}/confirm`);
}
