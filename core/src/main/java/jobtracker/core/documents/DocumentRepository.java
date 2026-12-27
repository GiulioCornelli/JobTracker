package jobtracker.core.documents;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface DocumentRepository extends JpaRepository<Document, UUID> {

	Optional<Document> findByIdAndProjectId(UUID id, UUID projectId);

	/** Senza i file PENDING (caricamenti non ancora confermati). */
	@Query("select d from Document d where d.projectId = ?1 and (d.fileStatus is null or d.fileStatus <> 'PENDING')"
			+ " order by d.createdAt desc")
	List<Document> findListedByProjectId(UUID projectId);

	List<Document> findByProjectIdAndAuthorIdAndFileStatusOrderByCreatedAtDesc(UUID projectId, UUID authorId,
			FileStatus fileStatus);

	@Query("select d.fileKey from Document d where d.projectId = ?1 and d.fileKey is not null")
	List<UUID> findFileKeysByProjectId(UUID projectId);
}
