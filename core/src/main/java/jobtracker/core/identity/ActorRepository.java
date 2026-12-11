package jobtracker.core.identity;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

interface ActorRepository extends JpaRepository<Actor, UUID> {

	Optional<Actor> findByName(String name);

	Optional<Actor> findFirstByKind(ActorKind kind);

	Optional<Actor> findByIdAndKind(UUID id, ActorKind kind);

	java.util.List<Actor> findAllByOrderByNameAsc();

	java.util.List<Actor> findAllByKindOrderByNameAsc(ActorKind kind);
}
