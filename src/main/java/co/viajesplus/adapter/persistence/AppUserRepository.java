package co.viajesplus.adapter.persistence;

import co.viajesplus.domain.model.AppUser;
import co.viajesplus.domain.model.Role;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {

    Optional<AppUser> findByUsername(String username);

    List<AppUser> findByRoleAndActiveTrueOrderByFullName(Role role);

    List<AppUser> findAllByOrderByRoleAscFullNameAsc();
}
