package jobtracker.core.identity;

import java.io.IOException;
import java.util.Collections;
import java.util.Enumeration;

import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Se manca `Authorization: Bearer`, presenta il cookie di sessione come Bearer al filtro del resource server
 * (quindi: prima l'header, poi il cookie). Va DOPO il CsrfFilter: il resource server di Spring disattiva il CSRF
 * per ogni richiesta in cui il suo resolver trova un token, e se il resolver leggesse anche il cookie il CSRF
 * sarebbe spento proprio per le richieste col cookie. Non e' un bean: lo registra SecurityConfig nella catena.
 */
final class CookieToBearerFilter extends OncePerRequestFilter {

	static final String COOKIE = "JT_SESSION";

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		// login e logout non usano il cookie: uno non valido non deve bloccarli (resterebbe l'utente chiuso fuori)
		boolean skip = hasBearerHeader(request) || request.getRequestURI().equals("/api/auth/login")
				|| request.getRequestURI().equals("/api/auth/logout");
		String token = skip ? null : cookie(request);
		chain.doFilter(token == null ? request : new BearerRequest(request, "Bearer " + token), response);
	}

	/** La richiesta porta un Bearer nell'header: solo in tal caso il CSRF non si applica. */
	static boolean hasBearerHeader(HttpServletRequest request) {
		String h = request.getHeader("Authorization");
		return h != null && h.regionMatches(true, 0, "Bearer ", 0, 7);
	}

	private static String cookie(HttpServletRequest request) {
		if (request.getCookies() != null) {
			for (Cookie c : request.getCookies()) {
				if (COOKIE.equals(c.getName()) && !c.getValue().isEmpty()) {
					return c.getValue();
				}
			}
		}
		return null;
	}

	private static final class BearerRequest extends HttpServletRequestWrapper {

		private final String authorization;

		BearerRequest(HttpServletRequest request, String authorization) {
			super(request);
			this.authorization = authorization;
		}

		@Override
		public String getHeader(String name) {
			return "Authorization".equalsIgnoreCase(name) ? authorization : super.getHeader(name);
		}

		@Override
		public Enumeration<String> getHeaders(String name) {
			return "Authorization".equalsIgnoreCase(name) ? Collections.enumeration(java.util.List.of(authorization))
					: super.getHeaders(name);
		}
	}
}
