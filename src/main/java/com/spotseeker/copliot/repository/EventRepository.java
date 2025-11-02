package com.spotseeker.copliot.repository;

import com.spotseeker.copliot.model.Event;
import com.spotseeker.copliot.model.Partner;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EventRepository extends JpaRepository<Event, Long> {

    Page<Event> findByPartnerAndStatus(Partner partner, String status, Pageable pageable);

    Page<Event> findByPartner(Partner partner, Pageable pageable);

    List<Event> findByPartner(Partner partner);

    Optional<Event> findByIdAndPartner(Long id, Partner partner);

    Page<Event> findByStatus(String status, Pageable pageable);

    Optional<Event> findByExternalEventId(String externalEventId);
}
