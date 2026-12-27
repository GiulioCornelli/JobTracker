package jobtracker.core.documents;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.modulith.events.core.EventPublicationRegistry;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import jobtracker.core.IntegrationTest;
import jobtracker.core.TestAuth;
import jobtracker.core.common.DocumentServiceUnavailableException;
import jobtracker.core.common.NotFoundException;
import jobtracker.core.governance.ActionGate;
import jobtracker.core.identity.ActorKind;
import jobtracker.core.identity.ActorRef;

@IntegrationTest
class FileFlowTest {

	@Autowired
	MockMvc mvc;
	@Autowired
	TestAuth auth;
	@Autowired
	DocumentRepository documents;
	@Autowired
	EventPublicationRegistry registry;
	@Autowired
	ActionGate gate;
	@MockitoBean
	DocumentServiceClient client;

	String createProject() throws Exception {
		return JsonPath.read(mvc.perform(auth.asUser(post("/api/projects").contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"P\",\"status\":\"IDEA\",\"priority\":\"MEDIUM\"}")))
				.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
	}

	ResultActions upload(String p) throws Exception {
		return mvc.perform(auth.asUser(post("/api/projects/{p}/files", p).contentType(MediaType.APPLICATION_JSON)
				.content("{\"fileName\":\"a.pdf\",\"size\":1234,\"contentType\":\"application/pdf\"}")));
	}

	void stubPresign() {
		when(client.presignUpload(any(), anyLong(), anyString())).thenAnswer(i -> new DocumentServiceClient.UploadPresign(
				i.getArgument(0), "http://garage/put", 300, Map.of("Content-Type", "application/pdf")));
	}

	String uploadOk(String p) throws Exception {
		stubPresign();
		return JsonPath.read(upload(p).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(),
				"$.documentId");
	}

	UUID keyOf(String did) {
		return documents.findById(UUID.fromString(did)).orElseThrow().getFileKey();
	}

	ResultActions confirm(String p, String d) throws Exception {
		return mvc.perform(auth.asUser(post("/api/projects/{p}/files/{d}/confirm", p, d)));
	}

	int listed(String p) throws Exception {
		return JsonPath.read(mvc.perform(auth.asUser(get("/api/projects/{p}/documents", p))).andReturn().getResponse()
				.getContentAsString(), "$.length()");
	}

	@AfterEach
	void defaultLevel() throws Exception {
		level("ON_APPROVAL");
	}

	void level(String level) throws Exception {
		mvc.perform(auth.asUser(put("/api/permissions/FILE_UPLOAD").contentType(MediaType.APPLICATION_JSON)
				.content("{\"level\":\"" + level + "\"}"))).andExpect(status().isOk());
	}

	ResultActions aiUpload(String p, String ai) throws Exception {
		return mvc.perform(TestAuth.asAi(post("/api/projects/{p}/files", p).contentType(MediaType.APPLICATION_JSON)
				.content("{\"fileName\":\"a.pdf\",\"size\":1234,\"contentType\":\"application/pdf\"}"), ai));
	}

	String proposeUpload(String p, String ai) throws Exception {
		return JsonPath.read(aiUpload(p, ai).andExpect(status().isAccepted()).andReturn().getResponse()
				.getContentAsString(), "$.proposalId");
	}

	ResultActions aiUploadUrl(String p, String d, String ai) throws Exception {
		return mvc.perform(TestAuth.asAi(post("/api/projects/{p}/files/{d}/upload-url", p, d), ai));
	}

	ResultActions aiConfirm(String p, String d, String ai) throws Exception {
		return mvc.perform(TestAuth.asAi(post("/api/projects/{p}/files/{d}/confirm", p, d), ai));
	}

	List<Map<String, Object>> pending(String p, String ai) throws Exception {
		return JsonPath.read(mvc.perform(TestAuth.asAi(get("/api/projects/{p}/files/pending", p), ai))
				.andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), "$");
	}

	@Test
	void upload_createsPendingDocument_withCoreGeneratedUuidKey() throws Exception {
		String p = createProject();
		stubPresign();
		String body = upload(p).andExpect(status().isCreated()).andExpect(jsonPath("$.uploadUrl").value("http://garage/put"))
				.andExpect(jsonPath("$.headers['Content-Type']").value("application/pdf"))
				.andExpect(jsonPath("$.expiresInSeconds").value(300)).andReturn().getResponse().getContentAsString();
		String did = JsonPath.read(body, "$.documentId");
		var key = ArgumentCaptor.forClass(UUID.class);
		verify(client).presignUpload(key.capture(), org.mockito.ArgumentMatchers.eq(1234L),
				org.mockito.ArgumentMatchers.eq("application/pdf"));
		Document d = documents.findById(UUID.fromString(did)).orElseThrow();
		assertThat(d.getFileKey()).isEqualTo(key.getValue());
		assertThat(d.getFileStatus()).isEqualTo(FileStatus.PENDING);
		assertThat(d.getType()).isEqualTo(DocumentType.FILE);
		assertThat(listed(p)).isZero();
	}

	@Test
	void upload_invalidInput_is400() throws Exception {
		String p = createProject();
		mvc.perform(auth.asUser(post("/api/projects/{p}/files", p).contentType(MediaType.APPLICATION_JSON)
				.content("{\"fileName\":\"a\",\"size\":0,\"contentType\":\"application/pdf\"}")))
				.andExpect(status().isBadRequest());
		mvc.perform(auth.asUser(post("/api/projects/{p}/files", p).contentType(MediaType.APPLICATION_JSON)
				.content("{\"fileName\":\"a\",\"size\":5,\"contentType\":\"pdf\"}"))).andExpect(status().isBadRequest());
	}

	@Test
	void upload_documentServiceDown_returns503() throws Exception {
		String p = createProject();
		when(client.presignUpload(any(), anyLong(), anyString()))
				.thenThrow(new DocumentServiceUnavailableException("down", null));
		upload(p).andExpect(status().isServiceUnavailable())
				.andExpect(jsonPath("$.detail").value("Document service unavailable"));
	}

	@Test
	void confirm_missingObject_returns409() throws Exception {
		String p = createProject();
		String d = uploadOk(p);
		when(client.head(any())).thenReturn(Optional.empty());
		confirm(p, d).andExpect(status().isConflict()).andExpect(jsonPath("$.detail").value("Upload not completed"));
		assertThat(listed(p)).isZero();
	}

	@Test
	void confirm_ok_makesFileListed() throws Exception {
		String p = createProject();
		String d = uploadOk(p);
		when(client.head(any())).thenReturn(Optional.of(new DocumentServiceClient.ObjectInfo(keyOf(d), 1234, "application/pdf")));
		confirm(p, d).andExpect(status().isOk()).andExpect(jsonPath("$.fileStatus").value("READY"));
		assertThat(listed(p)).isEqualTo(1);
	}

	@Test
	void download_pendingFile_returns409_readyReturnsUrl() throws Exception {
		String p = createProject();
		String d = uploadOk(p);
		mvc.perform(auth.asUser(get("/api/projects/{p}/files/{d}/download-url", p, d))).andExpect(status().isConflict());
		when(client.head(any())).thenReturn(Optional.of(new DocumentServiceClient.ObjectInfo(keyOf(d), 1234, "application/pdf")));
		confirm(p, d).andExpect(status().isOk());
		when(client.presignDownload(any())).thenReturn(new DocumentServiceClient.DownloadPresign(keyOf(d), "http://garage/get", 60));
		mvc.perform(auth.asUser(get("/api/projects/{p}/files/{d}/download-url", p, d))).andExpect(status().isOk())
				.andExpect(jsonPath("$.url").value("http://garage/get")).andExpect(jsonPath("$.expiresInSeconds").value(60));
	}

	@Test
	void delete_removesRow_andCallsDocumentServiceAfterCommit() throws Exception {
		String p = createProject();
		String d = uploadOk(p);
		UUID key = keyOf(d);
		mvc.perform(auth.asUser(delete("/api/projects/{p}/documents/{d}", p, d).param("version", "0")))
				.andExpect(status().is2xxSuccessful());
		assertThat(documents.findById(UUID.fromString(d))).isEmpty();
		verify(client, timeout(5000)).delete(key);
	}

	@Test
	void delete_documentServiceDown_keepsEventForRetry() throws Exception {
		String p = createProject();
		String d = uploadOk(p);
		UUID key = keyOf(d);
		doThrow(new DocumentServiceUnavailableException("down", null)).when(client).delete(key);
		mvc.perform(auth.asUser(delete("/api/projects/{p}/documents/{d}", p, d).param("version", "0")))
				.andExpect(status().is2xxSuccessful());
		verify(client, timeout(5000)).delete(key);
		assertThat(documents.findById(UUID.fromString(d))).isEmpty();
		Awaitility.await().atMost(java.time.Duration.ofSeconds(5)).untilAsserted(() -> assertThat(
				registry.findIncompletePublications().stream()
						.anyMatch(e -> e.getEvent() instanceof FileDocumentDeleted f && f.fileKey().equals(key)))
				.isTrue());
	}

	@Test
	void deleteProject_deletesAllItsFiles() throws Exception {
		String p = createProject();
		UUID k1 = keyOf(uploadOk(p));
		UUID k2 = keyOf(uploadOk(p));
		mvc.perform(auth.asUser(delete("/api/projects/{p}", p).param("version", "0")))
				.andExpect(status().is2xxSuccessful());
		verify(client, timeout(5000)).delete(k1);
		verify(client, timeout(5000)).delete(k2);
	}

	@Test
	void upload_fileNameOver200_is400() throws Exception {
		String p = createProject();
		mvc.perform(auth.asUser(post("/api/projects/{p}/files", p).contentType(MediaType.APPLICATION_JSON)
				.content("{\"fileName\":\"" + "a".repeat(201) + "\",\"size\":5,\"contentType\":\"a/b\"}")))
				.andExpect(status().isBadRequest());
	}

	@Test
	void ai_confirm_usersFile_is404_andStaysPending_atEveryLevel() throws Exception {
		String p = createProject();
		String d = uploadOk(p);
		String ai = auth.createAiToken("ai-confirm");
		for (String l : new String[] { "ON_APPROVAL", "ALLOWED" }) {
			level(l);
			aiConfirm(p, d, ai).andExpect(status().isNotFound());
			aiUploadUrl(p, d, ai).andExpect(status().isNotFound());
		}
		verify(client, never()).head(any());
		verify(client, times(1)).presignUpload(any(), anyLong(), anyString()); // solo quello dell'utente
		assertThat(documents.findById(UUID.fromString(d)).orElseThrow().getFileStatus()).isEqualTo(FileStatus.PENDING);
	}

	@Test
	void ai_deleteFileApproved_removesRow_andCallsDocumentService() throws Exception {
		String p = createProject();
		String d = uploadOk(p);
		UUID key = keyOf(d);
		String ai = auth.createAiToken("ai-del");
		String prop = JsonPath.read(mvc.perform(TestAuth.asAi(delete("/api/projects/{p}/documents/{d}", p, d)
				.param("version", "0"), ai)).andExpect(status().isAccepted()).andReturn().getResponse()
				.getContentAsString(), "$.proposalId");
		mvc.perform(auth.asUser(post("/api/proposals/{id}/approve", prop))).andExpect(status().isOk());
		assertThat(documents.findById(UUID.fromString(d))).isEmpty();
		verify(client, timeout(5000)).delete(key);
	}

	@Test
	void confirm_writesHistory() throws Exception {
		String p = createProject();
		String d = uploadOk(p);
		when(client.head(any())).thenReturn(Optional.of(new DocumentServiceClient.ObjectInfo(keyOf(d), 1234, "application/pdf")));
		confirm(p, d).andExpect(status().isOk());
		// una riga per il caricamento, una per la conferma
		mvc.perform(auth.asUser(get("/api/projects/{p}/history", p))).andExpect(status().isOk())
				.andExpect(jsonPath("$[?(@.action=='FILE_UPLOAD')]").value(org.hamcrest.Matchers.hasSize(2)));
	}

	@Test
	void ai_upload_isProposal_noDocument_noLink() throws Exception {
		String p = createProject();
		String ai = auth.createAiToken("ai-file");
		long before = documents.count();
		aiUpload(p, ai).andExpect(status().isAccepted()).andExpect(jsonPath("$.proposalId").exists())
				.andExpect(jsonPath("$.uploadUrl").doesNotExist());
		assertThat(documents.count()).isEqualTo(before);
		assertThat(pending(p, ai)).isEmpty();
		verify(client, never()).presignUpload(any(), anyLong(), anyString());
	}

	@Test
	void ai_upload_unknownProject_is404_notProposal() throws Exception {
		aiUpload(UUID.randomUUID().toString(), auth.createAiToken("ai-noproj")).andExpect(status().isNotFound());
	}

	@Test
	void ai_upload_forbidden_is403() throws Exception {
		level("FORBIDDEN");
		aiUpload(createProject(), auth.createAiToken("ai-forb")).andExpect(status().isForbidden());
		verify(client, never()).presignUpload(any(), anyLong(), anyString());
	}

	@Test
	void ai_upload_allowed_returnsLinkAtOnce() throws Exception {
		level("ALLOWED");
		String p = createProject();
		stubPresign();
		aiUpload(p, auth.createAiToken("ai-allowed")).andExpect(status().isCreated())
				.andExpect(jsonPath("$.uploadUrl").value("http://garage/put"));
	}

	@Test
	void ai_fullFlow_afterApproval_noSecondProposal() throws Exception {
		String p = createProject();
		String ai = auth.createAiToken("ai-flow");
		String other = auth.createAiToken("ai-flow-other");
		String prop = proposeUpload(p, ai);

		// approvazione con il document-service spento: non deve servire
		when(client.presignUpload(any(), anyLong(), anyString()))
				.thenThrow(new DocumentServiceUnavailableException("down", null));
		mvc.perform(auth.asUser(post("/api/proposals/{id}/approve", prop))).andExpect(status().isOk())
				.andExpect(jsonPath("$.result.fileStatus").value("PENDING"));
		verify(client, never()).presignUpload(any(), anyLong(), anyString());

		List<Map<String, Object>> mine = pending(p, ai);
		assertThat(mine).hasSize(1);
		assertThat(mine.get(0)).containsOnlyKeys("id", "fileName", "size", "contentType", "createdAt")
				.containsEntry("fileName", "a.pdf").containsEntry("size", 1234)
				.containsEntry("contentType", "application/pdf");
		assertThat(pending(p, other)).isEmpty();
		assertThat(listed(p)).isZero();
		String d = (String) mine.get(0).get("id");

		aiUploadUrl(p, d, other).andExpect(status().isNotFound());
		aiConfirm(p, d, other).andExpect(status().isNotFound());
		verify(client, never()).presignUpload(any(), anyLong(), anyString());
		verify(client, never()).head(any());

		reset(client);
		stubPresign();
		aiUploadUrl(p, d, ai).andExpect(status().isOk()).andExpect(jsonPath("$.documentId").value(d))
				.andExpect(jsonPath("$.uploadUrl").value("http://garage/put"))
				.andExpect(jsonPath("$.expiresInSeconds").value(300));
		// chiave, dimensione e tipo sono quelli salvati nel documento
		verify(client).presignUpload(keyOf(d), 1234, "application/pdf");

		when(client.head(any())).thenReturn(Optional.of(new DocumentServiceClient.ObjectInfo(keyOf(d), 1234, "application/pdf")));
		aiConfirm(p, d, ai).andExpect(status().isOk()).andExpect(jsonPath("$.fileStatus").value("READY"));
		aiConfirm(p, d, ai).andExpect(status().isOk()).andExpect(jsonPath("$.fileStatus").value("READY"));
		aiConfirm(p, d, other).andExpect(status().isNotFound());
		aiUploadUrl(p, d, ai).andExpect(status().isConflict());
		assertThat(listed(p)).isEqualTo(1);
		assertThat(pending(p, ai)).isEmpty();
		mvc.perform(auth.asUser(get("/api/proposals").param("status", "PENDING")))
				.andExpect(jsonPath("$[?(@.projectId=='" + p + "')]").isEmpty());

		// il consenso vale solo per il caricamento: cancellare il file resta una proposta
		mvc.perform(TestAuth.asAi(delete("/api/projects/{p}/documents/{d}", p, d).param("version", "1"), ai))
				.andExpect(status().isAccepted());
	}

	@Test
	void ai_upload_rejected_noDocument() throws Exception {
		String p = createProject();
		String ai = auth.createAiToken("ai-rej");
		long before = documents.count();
		mvc.perform(auth.asUser(post("/api/proposals/{id}/reject", proposeUpload(p, ai)))).andExpect(status().isOk());
		assertThat(documents.count()).isEqualTo(before);
		assertThat(pending(p, ai)).isEmpty();
	}

	@Test
	void ai_forbiddenAfterApproval_is403_onUploadUrlAndConfirm() throws Exception {
		String p = createProject();
		String ai = auth.createAiToken("ai-later");
		mvc.perform(auth.asUser(post("/api/proposals/{id}/approve", proposeUpload(p, ai)))).andExpect(status().isOk());
		String d = (String) pending(p, ai).get(0).get("id");
		level("FORBIDDEN");
		aiUploadUrl(p, d, ai).andExpect(status().isForbidden());
		aiConfirm(p, d, ai).andExpect(status().isForbidden());
		verify(client, never()).presignUpload(any(), anyLong(), anyString());
		verify(client, never()).head(any());
	}

	@Test
	void gate_itself_refusesAiConfirmOfUsersFile() throws Exception {
		String p = createProject();
		String d = uploadOk(p);
		var ai = new ActorRef(auth.createAiClient("ai-gate").id(), ActorKind.AI);
		var command = new Commands.ConfirmFile(UUID.fromString(p), UUID.fromString(d));
		assertThatThrownBy(() -> gate.submit(ai, command)).isInstanceOf(NotFoundException.class);
	}

	@Test
	void user_uploadUrl_onlyOnOwnPendingFile() throws Exception {
		String p = createProject();
		String d = uploadOk(p);
		mvc.perform(auth.asUser(post("/api/projects/{p}/files/{d}/upload-url", p, d))).andExpect(status().isOk());
		mvc.perform(auth.asUser(get("/api/projects/{p}/files/pending", p))).andExpect(status().isOk())
				.andExpect(jsonPath("$[0].id").value(d));
	}
}
