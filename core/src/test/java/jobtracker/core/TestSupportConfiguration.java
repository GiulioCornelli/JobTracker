package jobtracker.core;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.web.servlet.MockMvc;

@TestConfiguration(proxyBeanMethods = false)
public class TestSupportConfiguration {

	/** Sostituisce il Clock di produzione (e' @Primary) per poter far scadere i token. */
	@Bean
	@Primary
	MutableClock mutableClock() {
		return new MutableClock();
	}

	@Bean
	TestAuth testAuth(MockMvc mockMvc) {
		return new TestAuth(mockMvc);
	}
}
