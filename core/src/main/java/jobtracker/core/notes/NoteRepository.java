package jobtracker.core.notes;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

interface NoteRepository extends JpaRepository<Note, UUID> {

	Optional<Note> findByIdAndProjectId(UUID id, UUID projectId);

	List<Note> findByProjectIdIsNullOrderByCreatedAtDesc();

	List<Note> findByProjectIdOrderByCreatedAtDesc(UUID projectId);
}
