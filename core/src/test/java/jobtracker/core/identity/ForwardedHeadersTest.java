package jobtracker.core.identity;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

import jobtracker.core.IntegrationTest;

/** Dietro Traefik il core deve fidarsi di X-Forwarded-Proto: con HTTPS il cookie CSRF diventa Secure. */
@IntegrationTest
class ForwardedHeadersTest {

        @Autowired
        MockMvc mvc;

        @Test
        void forwardedHttps_makesCsrfCookieSecure() throws Exception {
                mvc.perform(get("/actuator/health").header("X-Forwarded-Proto", "https"))
                                .andExpect(status().isOk())
                                .andExpect(cookie().secure("XSRF-TOKEN", true));
        }

        @Test
        void plainHttp_csrfCookieNotSecure() throws Exception {
                mvc.perform(get("/actuator/health"))
                                .andExpect(status().isOk())
                                .andExpect(cookie().secure("XSRF-TOKEN", false));
        }
}