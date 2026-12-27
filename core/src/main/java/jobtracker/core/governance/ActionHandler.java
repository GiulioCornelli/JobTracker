package jobtracker.core.governance;

import jobtracker.core.identity.ActorRef;

/** Implementato dai moduli di dominio, uno per tipo di comando. Non apre transazioni: lo fa il gate. */
public interface ActionHandler<C> {

	Class<C> commandType();

	/** Azione di permesso del comando (es. OBJECTIVE_EDIT_OWN se l'autore e' questa AI). */
	Action classify(C command, ActorRef actor);

	Target target(C command);

	/** Stato "prima" mostrato nelle proposte; null per le creazioni. */
	Object currentState(C command);

	/**
	 * true se l'utente ha gia' dato il consenso a questo comando approvando un passo precedente: con livello
	 * ON_APPROVAL il gate lo esegue senza una nuova proposta. FORBIDDEN vale comunque.
	 */
	default boolean alreadyApproved(C command, ActorRef actor) {
		return false;
	}

	/** Esegue e controlla la version (ConflictException se superata). */
	Outcome execute(C command, ActorRef actor);
}
