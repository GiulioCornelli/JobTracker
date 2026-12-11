package jobtracker.core.governance;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** Traduce l'esito del gate in risposta HTTP: eseguito -> {@code ok} (o 204 se senza corpo), proposto -> 202. */
public final class GateResponse {

	private GateResponse() {
	}

	public static ResponseEntity<Object> of(GateResult result, HttpStatus ok) {
		return switch (result) {
			case GateResult.Executed e when e.result() == null -> ResponseEntity.noContent().build();
			case GateResult.Executed e -> ResponseEntity.status(ok).body(e.result());
			case GateResult.Proposed p -> ResponseEntity.accepted()
					.body(Map.of("proposalId", p.proposalId(), "status", "PENDING"));
		};
	}
}
