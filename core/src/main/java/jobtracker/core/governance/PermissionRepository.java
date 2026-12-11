package jobtracker.core.governance;

import org.springframework.data.jpa.repository.JpaRepository;

interface PermissionRepository extends JpaRepository<Permission, Action> {
}
