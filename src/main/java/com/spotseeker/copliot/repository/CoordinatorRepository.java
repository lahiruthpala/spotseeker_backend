package com.spotseeker.copliot.repository;

import com.spotseeker.copliot.model.Coordinator;
import com.spotseeker.copliot.model.PageKey;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

public interface CoordinatorRepository extends JpaRepository<Coordinator, Long> {

    Optional<Coordinator> findByUserIdAndEventId(Long userId, Long eventId);

    @Query("SELECT COUNT(p) > 0 FROM Coordinator c " +
            "JOIN c.accessiblePages p " +
            "WHERE c.userId = :userId " +
            "AND c.eventId = :eventId " +
            "AND p.key = :pageKey")
    boolean hasPageAccess(@Param("userId") Long userId,
                          @Param("eventId") Long eventId,
                          @Param("pageKey") PageKey pageKey);
}