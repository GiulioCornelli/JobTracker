import { Marked } from 'marked';
import DOMPurify from 'dompurify';

// DOMPurify toglie target: lo rimettiamo dopo la pulizia, sui soli link
DOMPurify.addHook('afterSanitizeAttributes', (node) => {
	if (node.tagName === 'A' && node.hasAttribute('href')) {
		node.setAttribute('target', '_blank');
		node.setAttribute('rel', 'noopener noreferrer');
	}
});

// Niente blocchi HTML: un <script> a inizio riga inghiottirebbe il Markdown seguente. L'HTML inline passa, DOMPurify lo ripulisce.
const md = new Marked({ tokenizer: { html: () => undefined } });

/** Markdown (anche di un'AI) -> HTML sicuro: sempre marked poi DOMPurify. */
export function renderMarkdown(src: string): string {
	return DOMPurify.sanitize(md.parse(src, { async: false }), { FORBID_TAGS: ['style', 'form', 'input', 'button', 'textarea', 'select'] });
}
