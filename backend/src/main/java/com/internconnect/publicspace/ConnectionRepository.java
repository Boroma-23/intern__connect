package com.internconnect.publicspace;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface ConnectionRepository extends JpaRepository<Connection, Long> {
    @Query("SELECT c FROM Connection c WHERE c.userAId = :uid OR c.userBId = :uid")
    List<Connection> findForUser(@Param("uid") Long uid);

    @Query("SELECT COUNT(c) FROM Connection c WHERE c.userAId = :uid OR c.userBId = :uid")
    long countForUser(@Param("uid") Long uid);

    Optional<Connection> findByUserAIdAndUserBId(Long a, Long b);
}
