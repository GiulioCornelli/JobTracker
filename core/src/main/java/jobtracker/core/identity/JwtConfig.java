package jobtracker.core.identity;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties({ JwtProperties.class, UserProperties.class })
class JwtConfig {

	static final String ISSUER = "jobtracker-core";

	@Bean
	JwtEncoder jwtEncoder(JwtProperties props) throws Exception {
		RSAKey key = new RSAKey.Builder(publicKey(props.publicKeyLocation()))
				.privateKey(privateKey(props.privateKeyLocation())).build();
		return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(key)));
	}

	@Bean
	JwtDecoder jwtDecoder(JwtProperties props, Clock clock, AiTokenValidator aiTokenValidator) throws Exception {
		NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(publicKey(props.publicKeyLocation())).build();
		// Duration.ZERO: nessuna tolleranza sulla scadenza. Il Clock del bean permette di far scadere i token nei test.
		JwtTimestampValidator timestamps = new JwtTimestampValidator(Duration.ZERO);
		timestamps.setClock(clock);
		decoder.setJwtValidator(
				new DelegatingOAuth2TokenValidator<>(timestamps, new JwtIssuerValidator(ISSUER), aiTokenValidator));
		return decoder;
	}

	private static RSAPrivateKey privateKey(Resource r) throws IOException, GeneralSecurityException {
		return (RSAPrivateKey) KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(der(r)));
	}

	private static RSAPublicKey publicKey(Resource r) throws IOException, GeneralSecurityException {
		return (RSAPublicKey) KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(der(r)));
	}

	private static byte[] der(Resource r) throws IOException {
		String pem = new String(r.getInputStream().readAllBytes());
		return Base64.getMimeDecoder().decode(pem.replaceAll("-----[A-Z ]+-----", ""));
	}
}
