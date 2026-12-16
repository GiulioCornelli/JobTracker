package jobtracker.core.overview;

import java.time.Duration;
import java.time.ZoneId;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("jobtracker.overview")
record OverviewProperties(Duration staleAfter, ZoneId zone) {
}
