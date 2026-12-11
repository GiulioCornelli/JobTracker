package jobtracker.core.governance;

import java.util.UUID;

public sealed interface GateResult {

	record Executed(Object result) implements GateResult {
	}

	record Proposed(UUID proposalId) implements GateResult {
	}
}
