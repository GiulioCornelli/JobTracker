package jobtracker.core.governance;

import java.time.Clock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jobtracker.core.identity.ActorRef;
import tools.jackson.databind.json.JsonMapper;

@Service
class DefaultActionGate implements ActionGate {

	private final Map<Class<?>, ActionHandler<?>> handlers = new HashMap<>();
	private final HistoryRepository history;
	private final JsonMapper json;
	private final Clock clock;

	DefaultActionGate(List<ActionHandler<?>> all, HistoryRepository history, JsonMapper json, Clock clock) {
		for (ActionHandler<?> h : all) {
			if (handlers.put(h.commandType(), h) != null) {
				throw new IllegalStateException("Piu' handler per il comando " + h.commandType().getName());
			}
		}
		this.history = history;
		this.json = json;
		this.clock = clock;
	}

	/** Esecuzione e riga di storico nella stessa transazione. Livelli di permesso e proposte: Task 2.4. */
	@Override
	@Transactional
	public GateResult submit(ActorRef actor, Object command) {
		return new GateResult.Executed(run(handler(command), command, actor));
	}

	@SuppressWarnings("unchecked")
	private ActionHandler<Object> handler(Object command) {
		ActionHandler<?> h = handlers.get(command.getClass());
		if (h == null) {
			throw new IllegalArgumentException("Nessun handler per " + command.getClass().getName());
		}
		return (ActionHandler<Object>) h;
	}

	private Object run(ActionHandler<Object> handler, Object command, ActorRef actor) {
		Action action = handler.classify(command, actor);
		Outcome o = handler.execute(command, actor);
		if (action == Action.PROJECT_DELETE) {
			// lo storico del progetto cancellato sparisce con lui (nessuna FK su project_id)
			history.deleteByProjectId(o.projectId());
		} else {
			history.save(new HistoryEntry(o.projectId(), actor.id(), null, action, o.targetType(), o.targetId(),
					toJson(o.before()), toJson(o.after()), clock.instant()));
		}
		return o.result();
	}

	private String toJson(Object view) {
		return view == null ? null : json.writeValueAsString(view);
	}
}
