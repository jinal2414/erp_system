package org.bisag.metadata.repository;

import org.bisag.metadata.models.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findById(Long id);
    User findByUsername(String username);
    User findFirstByUsername(String username);
    default User findLockedById(Long id) {
        return findById(id).orElse(null);
    }
}
