package jobtracker.core.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import jakarta.servlet.http.Cookie;
import jobtracker.core.IntegrationTest;
import jobtracker.core.TestAuth;

@IntegrationTest
class CsrfTest {

	@Autowired
	MockMvc mvc;
	@Autowired
	TestAuth auth;

	@Test
	void cookieAuth_postWithoutCsrfToken_returns403() throws Exception {
		mvc.perform(post("/api/ai-clients").cookie(auth.loginAsUser()).contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"csrf-no\"}")).andExpect(status().isForbidden());
	}

	@Test
	void cookieAuth_postWithMismatchedCsrfToken_returns403() throws Exception {
		mvc.perform(post("/api/ai-clients").cookie(auth.loginAsUser(), new Cookie("XSRF-TOKEN", "uno"))
				.header("X-XSRF-TOKEN", "due").contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"csrf-mismatch\"}")).andExpect(status().isForbidden());
	}

	@Test
	void cookieAuth_postWithCsrfToken_works() throws Exception {
		mvc.perform(auth.asUser(post("/api/ai-clients").contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"csrf-si\"}"))).andExpect(status().isCreated());
	}

	@Test
	void bearerAuth_postWithoutCsrfToken_isNotBlockedByCsrf() throws Exception {
		String token = auth.createAiToken("csrf-bearer");
		// 403 per ruolo (AI), ma dal filtro dei ruoli e non dal CSRF: il punto e' che arriva fino li'
		mvc.perform(TestAuth.asAi(post("/api/ai-clients").contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"x\"}"), token)).andExpect(status().isForbidden());
		// una POST valida con Bearer, senza CSRF, passa: logout
		mvc.perform(TestAuth.asAi(post("/api/auth/logout"), token)).andExpect(status().isNoContent());
	}

	@Test
	void nonBearerAuthorizationHeader_doesNotBypassCsrf() throws Exception {
		mvc.perform(post("/api/ai-clients").cookie(auth.loginAsUser()).header("Authorization", "Basic eHg6eHg=")
				.contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"csrf-basic\"}"))
				.andExpect(status().isForbidden());
	}

	@Test
	void get_setsReadableXsrfCookie() throws Exception {
		Cookie xsrf = mvc.perform(get("/api/auth/me").cookie(auth.loginAsUser())).andExpect(status().isOk())
				.andReturn().getResponse().getCookie("XSRF-TOKEN");
		assertThat(xsrf).isNotNull();
		assertThat(xsrf.isHttpOnly()).isFalse();
	}
}
