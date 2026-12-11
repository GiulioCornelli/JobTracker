package jobtracker.core.identity;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.core.io.Resource;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotNull;

/** Chiavi PEM (PKCS#8 la privata, X.509 la pubblica): se mancano l'app non parte. */
@Validated
@ConfigurationProperties("jobtracker.jwt")
record JwtProperties(@NotNull Resource privateKeyLocation, @NotNull Resource publicKeyLocation,
		@NotNull Duration userTtl, @NotNull Duration aiTtl) {
}
