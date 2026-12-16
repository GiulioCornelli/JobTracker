package jobtracker.core.overview;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Query nativa sulle tabelle (sola lettura): evita di aprire API pubbliche in projects/governance e dipendenze tra
 * moduli; l'accoppiamento e' solo sullo schema.
 */
@Service
@EnableConfigurationProperties(OverviewProperties.class)
class OverviewService {

	private static final String SQL = """
			SELECT p.id, p.name, p.status, p.priority, p.due_date,
			       count(o.id) FILTER (WHERE o.done) AS done, count(o.id) AS total,
			       coalesce((SELECT max(h.created_at) FROM history_entry h WHERE h.project_id = p.id), p.created_at) AS last_activity
			FROM project p LEFT JOIN objective o ON o.project_id = p.id
			GROUP BY p.id
			ORDER BY CASE p.priority WHEN 'HIGH' THEN 0 WHEN 'MEDIUM' THEN 1 ELSE 2 END, last_activity DESC
			""";

	private static final String DUE_SQL = """
			SELECT o.id, o.title, o.priority, o.due_date, p.id AS project_id, p.name AS project_name
			FROM objective o JOIN project p ON p.id = o.project_id
			WHERE NOT o.done AND p.status <> 'DONE' AND o.due_date <= :limit
			ORDER BY o.due_date, CASE o.priority WHEN 'HIGH' THEN 0 WHEN 'MEDIUM' THEN 1 ELSE 2 END, o.created_at
			""";

	private final JdbcClient jdbc;
	private final OverviewProperties props;
	private final Clock clock;

	OverviewService(JdbcClient jdbc, OverviewProperties props, Clock clock) {
		this.jdbc = jdbc;
		this.props = props;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	List<ProjectSummary> overview() {
		var threshold = clock.instant().minus(props.staleAfter());
		return jdbc.sql(SQL).query((rs, i) -> {
			int done = rs.getInt("done");
			int total = rs.getInt("total");
			var last = rs.getObject("last_activity", java.time.OffsetDateTime.class).toInstant();
			String status = rs.getString("status");
			return new ProjectSummary(rs.getObject("id", UUID.class), rs.getString("name"), status,
					rs.getString("priority"), done, total, total == 0 ? 0 : done * 100 / total, last,
					!"DONE".equals(status) && last.isBefore(threshold),
					rs.getObject("due_date", java.time.LocalDate.class));
		}).list();
	}

	/** Obiettivi non fatti con scadenza entro N giorni da oggi (nel fuso configurato), scaduti compresi. */
	@Transactional(readOnly = true)
	List<DueObjective> dueObjectives(int withinDays) {
		var limit = clock.instant().atZone(props.zone()).toLocalDate().plusDays(withinDays);
		return jdbc.sql(DUE_SQL).param("limit", limit).query((rs, i) -> new DueObjective(rs.getObject("id", UUID.class),
				rs.getString("title"), rs.getString("priority"), rs.getObject("due_date", java.time.LocalDate.class),
				rs.getObject("project_id", UUID.class), rs.getString("project_name"))).list();
	}
}
