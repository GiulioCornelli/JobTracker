package jobtracker.core.governance;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import jobtracker.core.common.ConflictException;
import jobtracker.core.common.ForbiddenActionException;
import jobtracker.core.common.NotFoundException;
import jobtracker.core.identity.ActorDirectory;
import jobtracker.core.identity.ActorKind;
import jobtracker.core.identity.ActorRef;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Service
class ProposalService {

	/** after = il comando proposto; before = stato corrente al momento della proposta. */
	record ProposalView(UUID id, ActorDirectory.Info actor, Action action, UUID projectId, String targetType,
			UUID targetId, JsonNode before, JsonNode after, ProposalStatus status, Instant createdAt) {
	}

	/** result: esito dell'esecuzione (es. il progetto creato), null per rifiuto o cancellazioni. */
	record Decision(UUID proposalId, ProposalStatus status, Object result) {
	}

	private final ProposalRepository proposals;
	private final DefaultActionGate gate;
	private final ActorDirectory actors;
	private final JsonMapper json;
	private final Clock clock;
	private final TransactionTemplate tx;

	ProposalService(ProposalRepository proposals, DefaultActionGate gate, ActorDirectory actors, JsonMapper json,
			Clock clock, TransactionTemplate tx) {
		this.tx = tx;
		this.proposals = proposals;
		this.gate = gate;
		this.actors = actors;
		this.json = json;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	List<ProposalView> list(ProposalStatus status) {
		List<Proposal> rows = status == null ? proposals.findAllByOrderByCreatedAtDescIdDesc()
				: proposals.findByStatusOrderByCreatedAtDescIdDesc(status);
		var infos = actors.infos(rows.stream().map(Proposal::getActorId).distinct().toList());
		return rows.stream().map(p -> new ProposalView(p.getId(), infos.get(p.getActorId()), p.getAction(),
				p.getProjectId(), p.getTargetType(), p.getTargetId(), parse(p.getBefore()), parse(p.getCommand()),
				p.getStatus(), p.getCreatedAt())).toList();
	}

	/**
	 * Una sola transazione: se l'handler lancia non cambia nulla. Se l'elemento e' cambiato (409) o non esiste
	 * piu' (404) la proposta non e' piu' approvabile: la transazione fa rollback e poi, in una separata, la
	 * proposta diventa SUPERSEDED; la risposta e' 409 in entrambi i casi.
	 */
	Decision approve(UUID id, ActorRef user) {
		try {
			return tx.execute(status -> {
				Proposal p = pending(id, user);
				// APPROVED va scritto prima dell'esecuzione: il gate chiude le altre PENDING sullo stesso elemento
				p.decide(ProposalStatus.APPROVED, user.id(), clock.instant());
				proposals.saveAndFlush(p);
				try {
					return new Decision(id, ProposalStatus.APPROVED, gate.executeApproved(p, user.id()));
				}
				catch (ConflictException | NotFoundException e) {
					throw new NotApprovable(e);
				}
			});
		}
		catch (NotApprovable e) {
			tx.executeWithoutResult(status -> proposals.findById(id)
					.ifPresent(p -> p.decide(ProposalStatus.SUPERSEDED, user.id(), clock.instant())));
			throw new ConflictException("Proposta superata: " + e.getCause().getMessage());
		}
	}

	private static class NotApprovable extends RuntimeException {
		NotApprovable(RuntimeException cause) {
			super(cause);
		}
	}

	@Transactional
	Decision reject(UUID id, ActorRef user) {
		pending(id, user).decide(ProposalStatus.REJECTED, user.id(), clock.instant());
		return new Decision(id, ProposalStatus.REJECTED, null);
	}

	private Proposal pending(UUID id, ActorRef user) {
		if (user.kind() != ActorKind.USER) { // difesa in profondita': la regola principale e' in SecurityConfig
			throw new ForbiddenActionException("Solo l'utente decide sulle proposte");
		}
		Proposal p = proposals.findForUpdate(id).orElseThrow(() -> new NotFoundException("Proposta non trovata"));
		if (p.getStatus() != ProposalStatus.PENDING) {
			throw new ConflictException("Proposta non piu' in attesa: " + p.getStatus());
		}
		return p;
	}

	private JsonNode parse(String s) {
		return s == null ? null : json.readTree(s);
	}
}
