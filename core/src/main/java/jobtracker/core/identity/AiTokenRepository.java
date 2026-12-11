package jobtracker.core.identity;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface AiTokenRepository extends JpaRepository<AiToken, UUID> {

	Optional<AiToken> findFirstByActorIdOrderByExpiresAtDesc(UUID actorId);

	@Modifying
	@Query("update AiToken t set t.revokedAt = :now where t.actorId = :actorId and t.revokedAt is null")
	int revokeAll(@Param("actorId") UUID actorId, @Param("now") Instant now);
}
