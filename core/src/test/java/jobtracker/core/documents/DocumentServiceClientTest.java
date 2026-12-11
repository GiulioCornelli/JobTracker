package jobtracker.core.documents;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withNoContent;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.restclient.test.autoconfigure.RestClientTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;

import jobtracker.core.common.DocumentServiceUnavailableException;

@RestClientTest(value = DocumentServiceClient.class, properties = "jobtracker.document-service.url=http://ds:9010")
class DocumentServiceClientTest {

	@Autowired
	DocumentServiceClient client;
	@Autowired
	MockRestServiceServer server;

	final UUID key = UUID.randomUUID();

	@Test
	void presignUpload_sendsKeySizeContentType() {
		server.expect(requestTo("http://ds:9010/api/presign/upload")).andExpect(method(HttpMethod.POST))
				.andExpect(jsonPath("$.key").value(key.toString())).andExpect(jsonPath("$.size").value(42))
				.andExpect(jsonPath("$.contentType").value("text/plain"))
				.andRespond(withSuccess("{\"key\":\"" + key + "\",\"url\":\"http://g/u\",\"expiresInSeconds\":300,"
						+ "\"headers\":{\"Content-Type\":\"text/plain\"}}", MediaType.APPLICATION_JSON));
		var r = client.presignUpload(key, 42, "text/plain");
		assertThat(r.url()).isEqualTo("http://g/u");
		assertThat(r.expiresInSeconds()).isEqualTo(300);
		assertThat(r.headers()).containsEntry("Content-Type", "text/plain");
		server.verify();
	}

	@Test
	void presignDownload_sendsKey() {
		server.expect(requestTo("http://ds:9010/api/presign/download")).andExpect(method(HttpMethod.POST))
				.andExpect(content().json("{\"key\":\"" + key + "\"}"))
				.andRespond(withSuccess("{\"key\":\"" + key + "\",\"url\":\"http://g/d\",\"expiresInSeconds\":60}",
						MediaType.APPLICATION_JSON));
		assertThat(client.presignDownload(key).url()).isEqualTo("http://g/d");
		server.verify();
	}

	@Test
	void head_found_andMissing() {
		server.expect(requestTo("http://ds:9010/api/objects/" + key)).andExpect(method(HttpMethod.GET))
				.andRespond(withSuccess("{\"key\":\"" + key + "\",\"size\":7,\"contentType\":\"a/b\"}",
						MediaType.APPLICATION_JSON));
		assertThat(client.head(key)).hasValueSatisfying(i -> assertThat(i.size()).isEqualTo(7));
		server.reset();
		server.expect(requestTo("http://ds:9010/api/objects/" + key)).andRespond(withResourceNotFound());
		assertThat(client.head(key)).isEmpty();
	}

	@Test
	void delete_204_and404AreSuccess() {
		server.expect(requestTo("http://ds:9010/api/objects/" + key)).andExpect(method(HttpMethod.DELETE))
				.andRespond(withNoContent());
		client.delete(key);
		server.verify();
		server.reset();
		server.expect(requestTo("http://ds:9010/api/objects/" + key)).andRespond(withResourceNotFound());
		assertThatCode(() -> client.delete(key)).doesNotThrowAnyException();
	}

	@Test
	void serverError_isUnavailable() {
		server.expect(requestTo("http://ds:9010/api/objects/" + key)).andRespond(withServerError());
		assertThatThrownBy(() -> client.head(key)).isInstanceOf(DocumentServiceUnavailableException.class);
	}
}
