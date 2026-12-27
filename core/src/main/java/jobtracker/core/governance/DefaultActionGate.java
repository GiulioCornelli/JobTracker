package jobtracker.core.governance;

import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jobtracker.core.common.ForbiddenActionException;
import jobtracker.core.identity.ActorKind;
import jobtracker.core.identity.ActorRef;
import tools.jackson.databind.json.JsonMapper;

@Service
class DefaultActionGate implements ActionGate {

	private final Map<Class<?>, ActionHandler<?>> handlers = new HashMap<>();
	private final HistoryRepository history;
	private final PermissionService permissions;
	private final ProposalRepository proposals;
	private final JsonMapper json;
	private final Clock clock;

	DefaultActionGate(List<ActionHandler<?>> all, HistoryRepository history, PermissionService permissions,
			ProposalRepository proposals, JsonMapper json, Clock clock) {
		for (ActionHandler<?> h : all) {
			if (handlers.put(h.commandType(), h) != null) {
				throw new IllegalStateException("Piu' handler per il comando " + h.commandType().getName());
			}
		}
		this.history = history;
		this.permissions = permissions;
		this.proposals = proposals;
		this.json = json;
		this.clock = clock;
	}

	/** L'utente esegue sempre; l'AI secondo il livello dell'azione. Tutto nella stessa transazione. */
	@Override
	@Transactional
	public GateResult submit(ActorRef actor, Object command) {
		ActionHandler<Object> handler = handler(command);
		if (actor.kind() == ActorKind.USER) {
			return new GateResult.Executed(run(handler, command, actor, null));
		}
		Action action = handler.classify(command, actor);
		return switch (permissions.level(action)) {
			case ALLOWED -> new GateResult.Executed(run(handler, command, actor, null));
			case FORBIDDEN -> throw forbidden(action);
			case ON_APPROVAL -> {
				if (handler.alreadyApproved(command, actor)) {
					yield new GateResult.Executed(run(handler, command, actor, null));
				}
				Proposal p = proposals.save(new Proposal(actor.id(), action, handler.target(command),
						command.getClass().getName(), toJson(command), toJson(handler.currentState(command)),
						clock.instant()));
				yield new GateResult.Proposed(p.getId());
			}
		};
	}

	@Override
	public void requireNotForbidden(ActorRef actor, Action action) {
		if (actor.kind() == ActorKind.AI && permissions.level(action) == PermissionLevel.FORBIDDEN) {
			throw forbidden(action);
		}
	}

	private static ForbiddenActionException forbidden(Action action) {
		return new ForbiddenActionException("Azione vietata all'AI: " + action);
	}

	/**
	 * Esegue una proposta approvata come l'AI che l'ha fatta, senza ricontrollare il livello (l'approvazione
	 * dell'utente e' l'autorizzazione). La classe viene risolta solo tra gli handler registrati.
	 */
	@SuppressWarnings("unchecked")
	Object executeApproved(Proposal p, UUID approverId) {
		ActionHandler<Object> handler = handlers.values().stream()
				.filter(h -> h.commandType().getName().equals(p.getCommandType())).findFirst()
				.map(h -> (ActionHandler<Object>) h)
				.orElseThrow(() -> new IllegalStateException("Comando sconosciuto: " + p.getCommandType()));
		Object command = json.readValue(p.getCommand(), handler.commandType());
		return run(handler, command, new ActorRef(p.getActorId(), ActorKind.AI), approverId);
	}

	@SuppressWarnings("unchecked")
	private ActionHandler<Object> handler(Object command) {
		ActionHandler<?> h = handlers.get(command.getClass());
		if (h == null) {
			throw new IllegalArgumentException("Nessun handler per " + command.getClass().getName());
		}
		return (ActionHandler<Object>) h;
	}

	private Object run(ActionHandler<Object> handler, Object command, ActorRef actor, UUID approvedBy) {
		Action action = handler.classify(command, actor);
		Outcome o = handler.execute(command, actor);
		if (action == Action.PROJECT_DELETE) {
			// lo storico del progetto cancellato sparisce con lui (nessuna FK su project_id)
			history.deleteByProjectId(o.projectId());
		} else {
			history.save(new HistoryEntry(o.projectId(), actor.id(), approvedBy, action, o.targetType(), o.targetId(),
					toJson(o.before()), toJson(o.after()), clock.instant()));
		}
		// le proposte in attesa sullo stesso elemento (o sul progetto cancellato) non valgono piu'
		Instant now = clock.instant();
		if (o.targetId() != null) {
			proposals.supersedeByTarget(o.targetType(), o.targetId(), now);
		}
		if (action == Action.PROJECT_DELETE) {
			proposals.supersedeByProject(o.projectId(), now);
		}
		return o.result();
	}

	private String toJson(Object view) {
		return view == null ? null : json.writeValueAsString(view);
	}
}
