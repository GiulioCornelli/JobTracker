package jobtracker.core.governance;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;

interface ProposalRepository extends JpaRepository<Proposal, UUID> {

	List<Proposal> findByStatusOrderByCreatedAtDescIdDesc(ProposalStatus status);

	List<Proposal> findAllByOrderByCreatedAtDescIdDesc();

	/** Blocco di riga: due approvazioni concorrenti non applicano due volte lo stesso comando. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select p from Proposal p where p.id = :id")
	Optional<Proposal> findForUpdate(UUID id);

	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("""
			update Proposal p set p.status = jobtracker.core.governance.ProposalStatus.SUPERSEDED, p.decidedAt = :now
			where p.status = jobtracker.core.governance.ProposalStatus.PENDING
			  and p.targetType = :type and p.targetId = :targetId""")
	void supersedeByTarget(String type, UUID targetId, Instant now);

	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("""
			update Proposal p set p.status = jobtracker.core.governance.ProposalStatus.SUPERSEDED, p.decidedAt = :now
			where p.status = jobtracker.core.governance.ProposalStatus.PENDING and p.projectId = :projectId""")
	void supersedeByProject(UUID projectId, Instant now);
}
