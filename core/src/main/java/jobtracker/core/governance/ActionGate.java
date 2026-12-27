package jobtracker.core.governance;

import jobtracker.core.identity.ActorRef;

/** Unico punto di scrittura: ogni modifica di ogni modulo passa da qui. */
public interface ActionGate {

	GateResult submit(ActorRef actor, Object command);

	/** Per le operazioni senza scrittura: ForbiddenActionException se l'azione e' vietata a questa AI. */
	void requireNotForbidden(ActorRef actor, Action action);
}
