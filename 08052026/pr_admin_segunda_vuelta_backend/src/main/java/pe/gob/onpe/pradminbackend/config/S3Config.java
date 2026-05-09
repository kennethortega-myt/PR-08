package pe.gob.onpe.pradminbackend.config;

import java.net.URI;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;
import software.amazon.awssdk.services.s3.S3Configuration;

@Configuration
public class S3Config {

	private final S3Properties properties;

	public S3Config(S3Properties properties) {
		this.properties = properties;
	}

	@Bean
	public S3Client s3Client() {
		S3ClientBuilder builder = S3Client.builder()
				.region(Region.of(properties.getRegion()))
				.credentialsProvider(DefaultCredentialsProvider.create())
				.serviceConfiguration(S3Configuration.builder()
						.pathStyleAccessEnabled(true)
						.build());

		String endpointUrl = properties.getS3().getEndpointUrl();
		if (endpointUrl != null && !endpointUrl.isBlank()) {
			builder.endpointOverride(URI.create(endpointUrl));
		}

		return builder.build();
	}

}
