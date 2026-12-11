package jobtracker.core.governance;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface HistoryRepository extends JpaRepository<HistoryEntry, UUID> {

	List<HistoryEntry> findByProjectIdOrderByCreatedAtDescIdDesc(UUID projectId, Limit limit);

	boolean existsByProjectId(UUID projectId);

	@Modifying
	@Query("delete from HistoryEntry h where h.projectId = :projectId")
	void deleteByProjectId(UUID projectId);
}
