package com.claimsplatform.users.infrastructure;

import com.claimsplatform.users.domain.User;
import com.claimsplatform.users.domain.UserRole;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, Long> {

	Optional<User> findByEmail(String email);

	boolean existsByEmail(String email);

	List<User> findByRoleAndActiveTrueOrderByNameAsc(UserRole role);

	@Query("SELECT u.id FROM User u WHERE LOCATE(LOWER(:query), LOWER(u.name)) > 0")
	Set<Long> findIdsByNameContainingIgnoreCase(@Param("query") String query);
}
