package jobtracker.core;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;

import jakarta.servlet.http.Cookie;

/**
 * Helper per i test d'integrazione (bean fornito da {@link TestSupportConfiguration}).
 * Utente di test: {@value #USERNAME} / {@value #PASSWORD}.
 */
public class TestAuth {

	public static final String USERNAME = "giulio";
	public static final String PASSWORD = "password-di-test-123";
	public static final String CSRF = "test-csrf-token";

	public record AiClient(UUID id, String token) {
	}

	private final MockMvc mvc;

	public TestAuth(MockMvc mvc) {
		this.mvc = mvc;
	}

	/** Esegue il login dell'utente e restituisce il cookie di sessione JT_SESSION. */
	public Cookie loginAsUser() throws Exception {
		MockHttpServletResponse r = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
				.content("{\"username\":\"%s\",\"password\":\"%s\"}".formatted(USERNAME, PASSWORD)))
				.andExpect(status().isNoContent()).andReturn().getResponse();
		return r.getCookie("JT_SESSION");
	}

	/** Autentica la richiesta come utente (cookie di sessione + coppia CSRF cookie/header, validi per i POST). */
	public MockHttpServletRequestBuilder asUser(MockHttpServletRequestBuilder request) throws Exception {
		return request.cookie(loginAsUser(), new Cookie("XSRF-TOKEN", CSRF)).header("X-XSRF-TOKEN", CSRF);
	}

	/** Autentica la richiesta come AI con il token dato. */
	public static MockHttpServletRequestBuilder asAi(MockHttpServletRequestBuilder request, String token) {
		return request.header("Authorization", "Bearer " + token);
	}

	/** Crea (come utente) un client AI e restituisce id e token. */
	public AiClient createAiClient(String name) throws Exception {
		String body = mvc.perform(asUser(post("/api/ai-clients").contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"%s\"}".formatted(name)))).andExpect(status().isCreated()).andReturn()
				.getResponse().getContentAsString();
		return new AiClient(UUID.fromString(JsonPath.read(body, "$.id")), JsonPath.read(body, "$.token"));
	}

	/** Crea un client AI e restituisce il suo bearer token. */
	public String createAiToken(String name) throws Exception {
		return createAiClient(name).token();
	}
}
