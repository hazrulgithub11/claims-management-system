package com.claimsplatform.users.infrastructure;

import com.claimsplatform.users.domain.User;
import com.claimsplatform.users.domain.UserRole;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {

	Optional<User> findByEmail(String email);

	boolean existsByEmail(String email);

	List<User> findByRoleAndActiveTrueOrderByNameAsc(UserRole role);
}
