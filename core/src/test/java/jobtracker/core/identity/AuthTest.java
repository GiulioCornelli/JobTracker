package jobtracker.core.identity;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.assertj.core.api.Assertions.assertThat;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.MockMvc;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;

import jakarta.servlet.http.Cookie;
import jobtracker.core.IntegrationTest;
import jobtracker.core.MutableClock;
import jobtracker.core.TestAuth;

@IntegrationTest
class AuthTest {

	@Autowired
	MockMvc mvc;
	@Autowired
	TestAuth auth;
	@Autowired
	MutableClock clock;

	@AfterEach
	void resetClock() {
		clock.reset();
	}

	private static String login(String user, String password) {
		return "{\"username\":\"%s\",\"password\":\"%s\"}".formatted(user, password);
	}

	@Test
	void login_ok_setsHttpOnlyCookie() throws Exception {
		mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
				.content(login(TestAuth.USERNAME, TestAuth.PASSWORD)))
				.andExpect(status().isNoContent())
				.andExpect(header().string("Set-Cookie", containsString("JT_SESSION=")))
				.andExpect(header().string("Set-Cookie", containsString("HttpOnly")))
				.andExpect(header().string("Set-Cookie", containsString("SameSite=Strict")))
				.andExpect(header().string("Set-Cookie", containsString("Path=/api")));
	}

	@Test
	void login_overHttps_cookieIsSecure() throws Exception {
		mvc.perform(post("/api/auth/login").header("X-Forwarded-Proto", "https")
				.contentType(MediaType.APPLICATION_JSON).content(login(TestAuth.USERNAME, TestAuth.PASSWORD)))
				.andExpect(status().isNoContent())
				.andExpect(header().string("Set-Cookie", containsString("Secure")));
	}

	@Test
	void login_overPlainHttp_cookieNotSecure() throws Exception {
		mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
				.content(login(TestAuth.USERNAME, TestAuth.PASSWORD)))
				.andExpect(status().isNoContent())
				.andExpect(header().string("Set-Cookie", not(containsString("Secure"))));
	}

	@Test
	void login_wrongPassword_and_unknownUser_return401WithSameBody() throws Exception {
		String wrong = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
				.content(login(TestAuth.USERNAME, "sbagliata-sbagliata")))
				.andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
		String unknown = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
				.content(login("nessuno", "sbagliata-sbagliata")))
				.andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
		assertThat(wrong).isEqualTo(unknown).contains("\"status\":401");
	}

	@Test
	void me_withCookie_returnsUser() throws Exception {
		mvc.perform(get("/api/auth/me").cookie(auth.loginAsUser()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.kind").value("USER"))
				.andExpect(jsonPath("$.name").value("giulio"))
				.andExpect(jsonPath("$.id").exists());
	}

	@Test
	void me_withoutToken_returns401() throws Exception {
		mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
	}

	private static String forgedToken() throws Exception {
		KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
		g.initialize(2048);
		KeyPair kp = g.generateKeyPair();
		RSAKey key = new RSAKey.Builder((RSAPublicKey) kp.getPublic()).privateKey((RSAPrivateKey) kp.getPrivate())
				.build();
		Instant now = Instant.now();
		return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(key)))
				.encode(JwtEncoderParameters.from(JwsHeader.with(SignatureAlgorithm.RS256).build(),
						JwtClaimsSet.builder().issuer("jobtracker-core").subject(UUID.randomUUID().toString())
								.claim("kind", "USER").id(UUID.randomUUID().toString()).issuedAt(now)
								.expiresAt(now.plus(Duration.ofDays(1))).build()))
				.getTokenValue();
	}

	@Test
	void me_tokenSignedWithOtherKey_returns401() throws Exception {
		String forged = forgedToken();
		mvc.perform(get("/api/auth/me").cookie(new Cookie("JT_SESSION", forged)))
				.andExpect(status().isUnauthorized());
		mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + forged))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void me_expiredUserToken_returns401() throws Exception {
		Cookie cookie = auth.loginAsUser();
		mvc.perform(get("/api/auth/me").cookie(cookie)).andExpect(status().isOk());
		clock.advance(Duration.ofDays(8));
		mvc.perform(get("/api/auth/me").cookie(cookie)).andExpect(status().isUnauthorized());
	}

	@Test
	void logout_clearsCookie() throws Exception {
		mvc.perform(auth.asUser(post("/api/auth/logout")))
				.andExpect(status().isNoContent())
				.andExpect(header().string("Set-Cookie", containsString("JT_SESSION=;")))
				.andExpect(header().string("Set-Cookie", containsString("Max-Age=0")));
	}

	@Test
	void actors_listsUserAndAiClients() throws Exception {
		auth.createAiToken("lista-attori");
		mvc.perform(auth.asUser(get("/api/actors")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[?(@.name=='giulio')].kind").value("USER"))
				.andExpect(jsonPath("$[?(@.name=='lista-attori')].kind").value("AI"));
	}

	@Test
	void unknownProtectedPath_returns401WithoutToken() throws Exception {
		mvc.perform(get("/api/actors")).andExpect(status().isUnauthorized());
		mvc.perform(get("/qualsiasi")).andExpect(status().isUnauthorized());
	}

	@Test
	void login_withInvalidSessionCookie_works() throws Exception {
		mvc.perform(post("/api/auth/login").cookie(new Cookie("JT_SESSION", forgedToken()))
				.contentType(MediaType.APPLICATION_JSON).content(login(TestAuth.USERNAME, TestAuth.PASSWORD)))
				.andExpect(status().isNoContent());
	}

	@Test
	void logout_withInvalidSessionCookie_clearsIt() throws Exception {
		mvc.perform(post("/api/auth/logout").cookie(new Cookie("JT_SESSION", forgedToken()),
				new Cookie("XSRF-TOKEN", TestAuth.CSRF)).header("X-XSRF-TOKEN", TestAuth.CSRF))
				.andExpect(status().isNoContent())
				.andExpect(header().string("Set-Cookie", containsString("Max-Age=0")));
	}

	@Test
	void logout_withoutCsrfToken_returns403() throws Exception {
		mvc.perform(post("/api/auth/logout").cookie(auth.loginAsUser())).andExpect(status().isForbidden());
	}
}
