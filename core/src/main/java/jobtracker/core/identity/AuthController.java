package jobtracker.core.identity;

import java.time.Duration;
import java.time.Instant;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jobtracker.core.common.NotFoundException;

@RestController
@RequestMapping("/api/auth")
class AuthController {

	record LoginRequest(@NotBlank String username, @NotBlank String password) {
	}

	private final IdentityService identity;
	private final java.time.Clock clock;

	AuthController(IdentityService identity, java.time.Clock clock) {
		this.identity = identity;
		this.clock = clock;
	}

	@PostMapping("/login")
	ResponseEntity<?> login(@Valid @RequestBody LoginRequest req, HttpServletRequest request) {
		return identity.login(req.username(), req.password()).<ResponseEntity<?>>map(t -> ResponseEntity.noContent()
				.header(HttpHeaders.SET_COOKIE,
						cookie(t.token(), Duration.between(clock.instant(), t.expiresAt()), request.isSecure()).toString())
				.build()).orElseGet(() -> {
					// stesso corpo per utente inesistente e password errata
					org.springframework.http.ProblemDetail p = org.springframework.http.ProblemDetail
							.forStatusAndDetail(HttpStatus.UNAUTHORIZED, "Credenziali non valide");
					return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
							.contentType(org.springframework.http.MediaType.APPLICATION_PROBLEM_JSON).body(p);
				});
	}

	@PostMapping("/logout")
	ResponseEntity<Void> logout(HttpServletRequest request) {
		return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO, request.isSecure()).toString()).build();
	}

	@GetMapping("/me")
	IdentityService.ActorView me() {
		return identity.actor(CurrentActor.get().id())
				.orElseThrow(() -> new BadCredentialsException("Attore inesistente"));
	}

	// Secure solo in HTTPS (X-Forwarded-Proto da Traefik): in HTTP il browser scarterebbe il cookie
	private static ResponseCookie cookie(String value, Duration maxAge, boolean secure) {
		return ResponseCookie.from(CookieToBearerFilter.COOKIE, value).httpOnly(true).secure(secure)
				.sameSite("Strict").path("/api").maxAge(maxAge).build();
	}
}
