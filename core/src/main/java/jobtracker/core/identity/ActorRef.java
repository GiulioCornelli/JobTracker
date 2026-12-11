package jobtracker.core.identity;

import java.util.UUID;

public record ActorRef(UUID id, ActorKind kind) {
}
