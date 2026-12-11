package jobtracker.core.identity;

import java.io.IOException;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Configuration(proxyBeanMethods = false)
class SecurityConfig {

	@Bean
	PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
		AuthenticationEntryPoint unauthorized = (req, res, e) -> problem(res, HttpStatus.UNAUTHORIZED,
				"Autenticazione mancante o non valida");
		AccessDeniedHandler denied = (req, res, e) -> problem(res, HttpStatus.FORBIDDEN, "Azione non consentita");

		http.sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.authorizeHttpRequests(a -> a
						.requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/auth/logout").permitAll()
						.requestMatchers("/actuator/health", "/v3/api-docs/**", "/swagger-ui/**",
								"/swagger-ui.html")
						.permitAll()
						.requestMatchers("/api/ai-clients/**").hasRole("USER")
						// fail-closed: sotto questi prefissi solo le GET sono per tutti, ogni altro metodo e' dell'utente
						.requestMatchers(HttpMethod.GET, "/api/permissions/**", "/api/proposals/**").authenticated()
						.requestMatchers("/api/permissions/**", "/api/proposals/**").hasRole("USER")
						.anyRequest().authenticated())
				// CSRF ignorato solo per il login e per le richieste con Bearer nell'header (un altro sito non puo'
				// impostarlo senza CORS); con il cookie serve la coppia XSRF-TOKEN / X-XSRF-TOKEN.
				.csrf(c -> c.spa().ignoringRequestMatchers(
						new OrRequestMatcher(PathPatternRequestMatcher.pathPattern(HttpMethod.POST, "/api/auth/login"),
								CookieToBearerFilter::hasBearerHeader)))
				.addFilterAfter(new CsrfCookieFilter(), CsrfFilter.class)
				.addFilterAfter(new CookieToBearerFilter(), CsrfCookieFilter.class)
				.oauth2ResourceServer(o -> o.authenticationEntryPoint(unauthorized).accessDeniedHandler(denied)
						.jwt(j -> j.jwtAuthenticationConverter(
								jwt -> (AbstractAuthenticationToken) new JwtAuthenticationToken(jwt,
										java.util.List.of(new SimpleGrantedAuthority(
												"ROLE_" + jwt.getClaimAsString("kind")))))))
				.exceptionHandling(e -> e.authenticationEntryPoint(unauthorized).accessDeniedHandler(denied));
		return http.build();
	}

	static void problem(HttpServletResponse res, HttpStatus status, String detail) throws IOException {
		res.setStatus(status.value());
		res.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		res.setCharacterEncoding("UTF-8");
		res.getWriter().write("{\"type\":\"about:blank\",\"title\":\"%s\",\"status\":%d,\"detail\":\"%s\"}"
				.formatted(status.getReasonPhrase(), status.value(), detail));
	}

	/** Con il token CSRF "differito" il cookie XSRF-TOKEN parte solo se qualcuno legge il token: lo si forza. */
	static final class CsrfCookieFilter extends OncePerRequestFilter {
		@Override
		protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
				throws ServletException, IOException {
			CsrfToken token = (CsrfToken) req.getAttribute(CsrfToken.class.getName());
			if (token != null) {
				token.getToken();
			}
			chain.doFilter(req, res);
		}
	}
}
