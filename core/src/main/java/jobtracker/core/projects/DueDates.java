package jobtracker.core.projects;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

final class DueDates {

	private DueDates() {
	}

	/** null = invariata, "" = svuota, yyyy-MM-dd = imposta (altro: 400). Chiamata dai controller, prima del gate. */
	static String check(String s) {
		if (s != null && !s.isEmpty()) {
			try {
				LocalDate.parse(s);
			} catch (DateTimeParseException e) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "dueDate non valida: usa yyyy-MM-dd");
			}
		}
		return s;
	}

	/** Applica il valore di un comando di modifica a quello attuale. */
	static LocalDate apply(LocalDate current, String s) {
		return s == null ? current : s.isEmpty() ? null : LocalDate.parse(s);
	}
}
