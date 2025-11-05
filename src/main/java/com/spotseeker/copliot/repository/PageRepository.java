package com.spotseeker.copliot.repository;

import com.spotseeker.copliot.model.Page;  // YOUR ENTITY
import com.spotseeker.copliot.model.PageKey;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.List;

public interface PageRepository extends JpaRepository<Page, Long> {

    List<Page> findAllByOrderByNameAsc();

    Optional<Page> findByKey(PageKey key);
}