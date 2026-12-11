package jobtracker.core.projects;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jobtracker.core.common.NotFoundException;

/** API pubblica di projects per gli altri moduli: verifica che un progetto esista. */
@Service
public class ProjectCatalog {

	private final ProjectRepository projects;

	ProjectCatalog(ProjectRepository projects) {
		this.projects = projects;
	}

	@Transactional(readOnly = true)
	public void requireExists(UUID projectId) {
		if (!projects.existsById(projectId)) {
			throw new NotFoundException("Progetto non trovato");
		}
	}
}
