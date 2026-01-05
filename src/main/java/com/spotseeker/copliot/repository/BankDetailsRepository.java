package com.spotseeker.copliot.repository;

import com.spotseeker.copliot.model.BankDetails;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface BankDetailsRepository extends JpaRepository<BankDetails, Long> {

    Optional<BankDetails> findByPartnerId(Long partnerId);

}
