package jobtracker.core.governance;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;

import jobtracker.core.IntegrationTest;
import jobtracker.core.TestAuth;

@IntegrationTest
class ProposalFlowTest {

	@Autowired
	MockMvc mvc;
	@Autowired
	TestAuth auth;
	@Autowired
	JdbcTemplate jdbc;

	String ai;
	String aiName;

	@BeforeEach
	void token() throws Exception {
		aiName = "ai-" + UUID.randomUUID().toString().substring(0, 8);
		ai = auth.createAiToken(aiName);
	}

	@AfterEach
	void restorePermissions() throws Exception {
		for (var e : PermissionMatrixTest.DEFAULTS.entrySet()) {
			mvc.perform(auth.asUser(json(put("/api/permissions/{a}", e.getKey()),
					"{\"level\":\"%s\"}".formatted(e.getValue())))).andExpect(status().isOk());
		}
	}

	static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder b, String body) {
		return b.contentType(MediaType.APPLICATION_JSON).content(body);
	}

	String createProject() throws Exception {
		return JsonPath.read(mvc.perform(auth.asUser(json(post("/api/projects"),
				"{\"name\":\"P\",\"status\":\"IDEA\",\"priority\":\"MEDIUM\"}"))).andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString(), "$.id");
	}

	String proposeEdit(String p, String name) throws Exception {
		return JsonPath.read(mvc.perform(TestAuth.asAi(json(patch("/api/projects/{p}", p),
				"{\"version\":0,\"name\":\"%s\"}".formatted(name)), ai)).andExpect(status().isAccepted()).andReturn()
				.getResponse().getContentAsString(), "$.proposalId");
	}

	@Test
	void approve_appliesChange_andHistoryShowsAiAndApprover() throws Exception {
		String p = createProject();
		String id = proposeEdit(p, "da-AI");
		mvc.perform(auth.asUser(get("/api/proposals?status=PENDING"))).andExpect(status().isOk())
				.andExpect(jsonPath("$[?(@.id=='%s')].actor.name".formatted(id)).value(aiName))
				.andExpect(jsonPath("$[?(@.id=='%s')].after.name".formatted(id)).value("da-AI"))
				.andExpect(jsonPath("$[?(@.id=='%s')].before.name".formatted(id)).value("P"));
		mvc.perform(auth.asUser(post("/api/proposals/{id}/approve", id))).andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("APPROVED"));
		mvc.perform(auth.asUser(get("/api/projects/{p}", p))).andExpect(jsonPath("$.name").value("da-AI"));
		mvc.perform(auth.asUser(get("/api/projects/{p}/history", p))).andExpect(jsonPath("$[0].action").value("PROJECT_EDIT"))
				.andExpect(jsonPath("$[0].actor.name").value(aiName))
				.andExpect(jsonPath("$[0].approvedBy.kind").value("USER"));
		// seconda approvazione e rifiuto dopo la decisione: 409; id sconosciuto: 404
		mvc.perform(auth.asUser(post("/api/proposals/{id}/approve", id))).andExpect(status().isConflict());
		mvc.perform(auth.asUser(post("/api/proposals/{id}/reject", id))).andExpect(status().isConflict());
		mvc.perform(auth.asUser(post("/api/proposals/{id}/approve", UUID.randomUUID())))
				.andExpect(status().isNotFound());
	}

	@Test
	void approve_createProposal_createsAsAi() throws Exception {
		String id = JsonPath.read(mvc.perform(TestAuth.asAi(json(post("/api/projects"),
				"{\"name\":\"proposto\",\"status\":\"IDEA\",\"priority\":\"LOW\"}"), ai))
				.andExpect(status().isAccepted()).andReturn().getResponse().getContentAsString(), "$.proposalId");
		String created = mvc.perform(auth.asUser(post("/api/proposals/{id}/approve", id))).andExpect(status().isOk())
				.andExpect(jsonPath("$.result.id").isNotEmpty()).andReturn().getResponse().getContentAsString();
		String p = JsonPath.read(created, "$.result.id");
		mvc.perform(auth.asUser(get("/api/projects/{p}", p))).andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("proposto"))
				.andExpect(jsonPath("$.createdBy.kind").value("AI"))
				.andExpect(jsonPath("$.createdBy.name").value(aiName))
				.andExpect(jsonPath("$.owner.kind").value("USER"));
		mvc.perform(auth.asUser(get("/api/projects/{p}/history", p))).andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].action").value("PROJECT_CREATE"))
				.andExpect(jsonPath("$[0].actor.name").value(aiName))
				.andExpect(jsonPath("$[0].approvedBy.kind").value("USER"));
	}

	@Test
	void reject_changesNothing() throws Exception {
		String p = createProject();
		String id = proposeEdit(p, "no");
		mvc.perform(auth.asUser(post("/api/proposals/{id}/reject", id))).andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("REJECTED"));
		mvc.perform(auth.asUser(get("/api/projects/{p}", p))).andExpect(jsonPath("$.name").value("P"))
				.andExpect(jsonPath("$.version").value(0));
		mvc.perform(auth.asUser(get("/api/projects/{p}/history", p))).andExpect(jsonPath("$.length()").value(1));
		mvc.perform(auth.asUser(post("/api/proposals/{id}/approve", id))).andExpect(status().isConflict());
	}

	@Test
	void proposal_becomesSuperseded_whenTargetChanges() throws Exception {
		String p = createProject();
		String id = proposeEdit(p, "da-AI");
		mvc.perform(auth.asUser(json(patch("/api/projects/{p}", p), "{\"version\":0,\"name\":\"da-utente\"}")))
				.andExpect(status().isOk());
		mvc.perform(auth.asUser(get("/api/proposals?status=SUPERSEDED")))
				.andExpect(jsonPath("$[?(@.id=='%s')]".formatted(id)).exists());
		mvc.perform(auth.asUser(post("/api/proposals/{id}/approve", id))).andExpect(status().isConflict());
		mvc.perform(auth.asUser(get("/api/projects/{p}", p))).andExpect(jsonPath("$.name").value("da-utente"));
	}

	@Test
	void approve_staleVersion_409_andProposalBecomesSuperseded() throws Exception {
		String p = createProject();
		String id = proposeEdit(p, "da-AI");
		// modifica che non passa dal gate non esiste: simulo versione superata con una proposta su version vecchia
		String stale = JsonPath.read(mvc.perform(TestAuth.asAi(json(patch("/api/projects/{p}", p),
				"{\"version\":7,\"name\":\"x\"}"), ai)).andExpect(status().isAccepted()).andReturn().getResponse()
				.getContentAsString(), "$.proposalId");
		mvc.perform(auth.asUser(post("/api/proposals/{id}/approve", stale))).andExpect(status().isConflict());
		mvc.perform(auth.asUser(get("/api/proposals?status=SUPERSEDED")))
				.andExpect(jsonPath("$[?(@.id=='%s')]".formatted(stale)).exists());
		mvc.perform(auth.asUser(get("/api/proposals?status=PENDING")))
				.andExpect(jsonPath("$[?(@.id=='%s')]".formatted(stale)).doesNotExist())
				.andExpect(jsonPath("$[?(@.id=='%s')]".formatted(id)).exists());
		mvc.perform(auth.asUser(get("/api/projects/{p}", p))).andExpect(jsonPath("$.name").value("P"));
	}

	@Test
	void approve_targetGone_409_andProposalBecomesSuperseded() throws Exception {
		String p = createProject();
		String n = JsonPath.read(mvc.perform(auth.asUser(json(post("/api/projects/{p}/notes", p), "{\"text\":\"a\"}")))
				.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
		String id = JsonPath.read(mvc.perform(TestAuth.asAi(json(patch("/api/projects/{p}/notes/{n}", p, n),
				"{\"version\":0,\"text\":\"b\"}"), ai)).andExpect(status().isAccepted()).andReturn().getResponse()
				.getContentAsString(), "$.proposalId");
		jdbc.update("delete from note where id = ?", UUID.fromString(n)); // fuori dal gate: nessuna chiusura automatica
		mvc.perform(auth.asUser(post("/api/proposals/{id}/approve", id))).andExpect(status().isConflict());
		mvc.perform(auth.asUser(get("/api/proposals?status=SUPERSEDED")))
				.andExpect(jsonPath("$[?(@.id=='%s')]".formatted(id)).exists());
	}

	@Test
	void approve_noteEdit_appliesChange() throws Exception {
		String p = createProject();
		String n = JsonPath.read(mvc.perform(auth.asUser(json(post("/api/projects/{p}/notes", p), "{\"text\":\"a\"}")))
				.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
		String id = JsonPath.read(mvc.perform(TestAuth.asAi(json(patch("/api/projects/{p}/notes/{n}", p, n),
				"{\"version\":0,\"text\":\"b\"}"), ai)).andExpect(status().isAccepted()).andReturn().getResponse()
				.getContentAsString(), "$.proposalId");
		mvc.perform(auth.asUser(post("/api/proposals/{id}/approve", id))).andExpect(status().isOk());
		mvc.perform(auth.asUser(get("/api/projects/{p}/notes", p))).andExpect(jsonPath("$[0].text").value("b"));
	}

	int pending() throws Exception {
		return JsonPath.read(mvc.perform(auth.asUser(get("/api/proposals?status=PENDING"))).andReturn().getResponse()
				.getContentAsString(), "$.length()");
	}

	@Test
	void ai_createOnMissingProject_is404_andStoresNoProposal() throws Exception {
		mvc.perform(auth.asUser(json(put("/api/permissions/NOTE_CREATE"), "{\"level\":\"ON_APPROVAL\"}")))
				.andExpect(status().isOk());
		int before = pending();
		UUID p = UUID.randomUUID();
		mvc.perform(TestAuth.asAi(json(post("/api/projects/{p}/notes", p), "{\"text\":\"a\"}"), ai))
				.andExpect(status().isNotFound());
		mvc.perform(TestAuth.asAi(json(post("/api/projects/{p}/documents", p),
				"{\"type\":\"LINK\",\"title\":\"t\",\"url\":\"https://x.org\"}"), ai))
				.andExpect(status().isNotFound());
		mvc.perform(TestAuth.asAi(json(post("/api/projects/{p}/objectives", p), "{\"title\":\"t\",\"priority\":\"LOW\"}"),
				ai)).andExpect(status().isNotFound());
		assertThat(pending()).isEqualTo(before);
	}

	@Test
	void projectDeleted_supersedesItsProposals() throws Exception {
		String p = createProject();
		String id = proposeEdit(p, "da-AI");
		mvc.perform(auth.asUser(delete("/api/projects/{p}?version=0", p))).andExpect(status().is2xxSuccessful());
		mvc.perform(auth.asUser(get("/api/proposals?status=SUPERSEDED")))
				.andExpect(jsonPath("$[?(@.id=='%s')]".formatted(id)).exists());
	}

	@Test
	void ai_cannotApproveOrReject_evenOwnProposal() throws Exception {
		String p = createProject();
		String id = proposeEdit(p, "da-AI");
		mvc.perform(TestAuth.asAi(post("/api/proposals/{id}/approve", id), ai)).andExpect(status().isForbidden());
		mvc.perform(TestAuth.asAi(post("/api/proposals/{id}/reject", id), ai)).andExpect(status().isForbidden());
		mvc.perform(TestAuth.asAi(post("/api/proposals/{id}/approve/", id), ai)).andExpect(status().isForbidden());
		mvc.perform(auth.asUser(get("/api/projects/{p}", p))).andExpect(jsonPath("$.name").value("P"));
		mvc.perform(auth.asUser(get("/api/proposals?status=PENDING")))
				.andExpect(jsonPath("$[?(@.id=='%s')]".formatted(id)).exists());
	}

	@Test
	void ai_cannotChangePermissions() throws Exception {
		mvc.perform(TestAuth.asAi(json(put("/api/permissions/PROJECT_DELETE"), "{\"level\":\"ALLOWED\"}"), ai))
				.andExpect(status().isForbidden());
		mvc.perform(TestAuth.asAi(json(put("/api/permissions/PROJECT_DELETE/"), "{\"level\":\"ALLOWED\"}"), ai))
				.andExpect(status().isForbidden());
		mvc.perform(auth.asUser(get("/api/permissions")))
				.andExpect(jsonPath("$[?(@.action=='PROJECT_DELETE')].level").value("FORBIDDEN"));
	}

	@Test
	void ai_canReadPermissionsAndProposals() throws Exception {
		mvc.perform(TestAuth.asAi(get("/api/permissions"), ai)).andExpect(status().isOk());
		mvc.perform(TestAuth.asAi(get("/api/proposals"), ai)).andExpect(status().isOk());
	}

	@Test
	void changedPermission_isApplied() throws Exception {
		String p = createProject();
		mvc.perform(auth.asUser(json(put("/api/permissions/PROJECT_DELETE"), "{\"level\":\"ALLOWED\"}")))
				.andExpect(status().isOk());
		mvc.perform(TestAuth.asAi(delete("/api/projects/{p}?version=0", p), ai)).andExpect(status().is2xxSuccessful());
		mvc.perform(auth.asUser(get("/api/projects/{p}", p))).andExpect(status().isNotFound());
	}
}
