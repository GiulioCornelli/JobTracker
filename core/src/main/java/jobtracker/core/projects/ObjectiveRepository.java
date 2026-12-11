package jobtracker.core.projects;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

interface ObjectiveRepository extends JpaRepository<Objective, UUID> {

	Optional<Objective> findByIdAndProjectId(UUID id, UUID projectId);

	List<Objective> findByProjectId(UUID projectId);
}
