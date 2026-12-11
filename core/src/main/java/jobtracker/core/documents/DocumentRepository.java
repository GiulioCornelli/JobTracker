package jobtracker.core.documents;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

interface DocumentRepository extends JpaRepository<Document, UUID> {

	Optional<Document> findByIdAndProjectId(UUID id, UUID projectId);

	List<Document> findByProjectIdOrderByCreatedAtDesc(UUID projectId);
}
