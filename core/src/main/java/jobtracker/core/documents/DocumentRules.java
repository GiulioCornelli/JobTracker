package jobtracker.core.documents;

import java.net.URI;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Validazioni di formato (400) condivise da controller e handler. */
final class DocumentRules {

	/** Lunghezza massima del Markdown in caratteri (~1 MB di testo latino). */
	static final int MAX_CONTENT = 1_000_000;

	private DocumentRules() {
	}

	static void bad(String message) {
		throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
	}

	static void checkContent(String content) {
		if (content != null && content.length() > MAX_CONTENT) {
			bad("Contenuto oltre " + MAX_CONTENT + " caratteri");
		}
	}

	/** Solo http/https con host, schema case-insensitive. */
	static void checkUrl(String url) {
		try {
			URI u = new URI(url);
			String s = u.getScheme();
			if (s == null || !(s.equalsIgnoreCase("http") || s.equalsIgnoreCase("https")) || u.getHost() == null) {
				bad("L'url deve essere http o https");
			}
		}
		catch (java.net.URISyntaxException e) {
			bad("Url non valido");
		}
	}
}
