package jobtracker.core.identity;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import jobtracker.core.IntegrationTest;
import jobtracker.core.MutableClock;
import jobtracker.core.TestAuth;

@IntegrationTest
class AiTokenTest {

	@Autowired
	MockMvc mvc;
	@Autowired
	TestAuth auth;
	@Autowired
	MutableClock clock;
	@Autowired
	TokenService tokenService;
	@Autowired
	AiTokenRepository aiTokens;

	@AfterEach
	void resetClock() {
		clock.reset();
	}

	@Test
	void createAiClient_returnsTokenOnce() throws Exception {
		mvc.perform(auth.asUser(post("/api/ai-clients").contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"claude-code\"}")))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.token").isNotEmpty())
				.andExpect(jsonPath("$.name").value("claude-code"))
				.andExpect(jsonPath("$.expiresAt").exists());
		mvc.perform(auth.asUser(get("/api/ai-clients")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[?(@.name=='claude-code')]").exists())
				.andExpect(jsonPath("$[0].token").doesNotExist())
				.andExpect(jsonPath("$[?(@.name=='claude-code')].revoked").value(false));
	}

	@Test
	void duplicateName_returns409() throws Exception {
		auth.createAiToken("doppio");
		mvc.perform(auth.asUser(post("/api/ai-clients").contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"doppio\"}")))
				.andExpect(status().isConflict());
	}

	@Test
	void aiToken_inAuthorizationHeader_works() throws Exception {
		String token = auth.createAiToken("header-ok");
		mvc.perform(TestAuth.asAi(get("/api/auth/me"), token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.kind").value("AI"))
				.andExpect(jsonPath("$.name").value("header-ok"));
	}

	@Test
	void revokedAiToken_returns401() throws Exception {
		TestAuth.AiClient c = auth.createAiClient("revocato");
		mvc.perform(TestAuth.asAi(get("/api/auth/me"), c.token())).andExpect(status().isOk());
		mvc.perform(auth.asUser(delete("/api/ai-clients/{id}/token", c.id()))).andExpect(status().isNoContent());
		mvc.perform(TestAuth.asAi(get("/api/auth/me"), c.token())).andExpect(status().isUnauthorized());
		mvc.perform(auth.asUser(get("/api/ai-clients")))
				.andExpect(jsonPath("$[?(@.name=='revocato')].revoked").value(true));
	}

	@Test
	void rotatedAiToken_oldOneReturns401() throws Exception {
		TestAuth.AiClient c = auth.createAiClient("ruotato");
		String body = mvc.perform(auth.asUser(post("/api/ai-clients/{id}/token", c.id())))
				.andExpect(status().isOk()).andExpect(jsonPath("$.token").isNotEmpty())
				.andReturn().getResponse().getContentAsString();
		String fresh = com.jayway.jsonpath.JsonPath.read(body, "$.token");
		mvc.perform(TestAuth.asAi(get("/api/auth/me"), c.token())).andExpect(status().isUnauthorized());
		mvc.perform(TestAuth.asAi(get("/api/auth/me"), fresh)).andExpect(status().isOk());
	}

	@Test
	void expiredAiToken_returns401() throws Exception {
		String token = auth.createAiToken("scaduto");
		clock.advance(Duration.ofDays(89));
		mvc.perform(TestAuth.asAi(get("/api/auth/me"), token)).andExpect(status().isOk());
		clock.advance(Duration.ofDays(2));
		mvc.perform(TestAuth.asAi(get("/api/auth/me"), token)).andExpect(status().isUnauthorized());
	}

	@Test
	void ai_cannotManageAiClients() throws Exception {
		TestAuth.AiClient c = auth.createAiClient("non-gestore");
		mvc.perform(TestAuth.asAi(post("/api/ai-clients").contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"altro\"}"), c.token())).andExpect(status().isForbidden());
		mvc.perform(TestAuth.asAi(get("/api/ai-clients"), c.token())).andExpect(status().isForbidden());
		mvc.perform(TestAuth.asAi(post("/api/ai-clients/{id}/token", c.id()), c.token()))
				.andExpect(status().isForbidden());
		mvc.perform(TestAuth.asAi(delete("/api/ai-clients/{id}/token", c.id()), c.token()))
				.andExpect(status().isForbidden());
		// il token non e' stato toccato
		mvc.perform(TestAuth.asAi(get("/api/auth/me"), c.token())).andExpect(status().isOk());
	}

	@Test
	void validSignatureButUnknownJti_returns401() throws Exception {
		TestAuth.AiClient c = auth.createAiClient("jti-ignoto");
		String forged = tokenService.issue(c.id(), ActorKind.AI).token(); // firmato bene, jti mai registrato
		mvc.perform(TestAuth.asAi(get("/api/auth/me"), forged)).andExpect(status().isUnauthorized());
	}

	@Test
	void jtiOfAnotherActor_returns401() throws Exception {
		TestAuth.AiClient a = auth.createAiClient("attore-a");
		TestAuth.AiClient b = auth.createAiClient("attore-b");
		TokenService.Issued t = tokenService.issue(b.id(), ActorKind.AI);
		aiTokens.save(new AiToken(t.jti(), a.id(), t.expiresAt())); // il jti appartiene ad A, il sub e' B
		mvc.perform(TestAuth.asAi(get("/api/auth/me"), t.token())).andExpect(status().isUnauthorized());
	}

	@Test
	void login_withAiClientName_returns401() throws Exception {
		auth.createAiToken("no-login-ai");
		mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
				.content("{\"username\":\"no-login-ai\",\"password\":\"qualsiasi-password-1\"}"))
				.andExpect(status().isUnauthorized());
	}
}
