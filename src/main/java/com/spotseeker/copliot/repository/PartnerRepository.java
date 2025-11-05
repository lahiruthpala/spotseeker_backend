package com.spotseeker.copliot.repository;

import com.spotseeker.copliot.model.Partner;
import com.spotseeker.copliot.model.PartnerApplicationStatus;
import com.spotseeker.copliot.model.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PartnerRepository extends JpaRepository<Partner, Long> {
    Optional<Partner> findByUser(User user);
    Optional<Partner> findByUserId(Long userId);
    Optional<Partner> findByBusinessEmail(String email);
    boolean existsByBusinessEmail(String email);
    Page<Partner> findByRegistrationStatus(Partner.RegistrationStatus status, Pageable pageable);
    Page<Partner> findByApplicationStatus(PartnerApplicationStatus status, Pageable pageable);
    Page<Partner> findByOnboardingStep(Partner.OnboardingStep onboardingStep, Pageable pageable);
    Page<Partner> findByApplicationStatusAndOnboardingStep(PartnerApplicationStatus applicationStatus, Partner.OnboardingStep onboardingStep, Pageable pageable);
    Page<Partner> findByRegistrationStatusAndOnboardingStep(Partner.RegistrationStatus registrationStatus, Partner.OnboardingStep onboardingStep, Pageable pageable);
}
