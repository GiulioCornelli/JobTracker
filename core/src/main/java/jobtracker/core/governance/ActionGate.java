package jobtracker.core.governance;

import jobtracker.core.identity.ActorRef;

/** Unico punto di scrittura: ogni modifica di ogni modulo passa da qui. */
public interface ActionGate {

	GateResult submit(ActorRef actor, Object command);
}
