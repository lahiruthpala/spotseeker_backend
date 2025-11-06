package com.spotseeker.copliot.repository;

import com.spotseeker.copliot.model.BankDetails;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BankDetailsRepository extends JpaRepository<BankDetails, Long> {

    List<BankDetails> findByPartnerId(Long partnerId);

}
