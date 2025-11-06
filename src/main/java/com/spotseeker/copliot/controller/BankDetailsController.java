package com.spotseeker.copliot.controller;

import com.spotseeker.copliot.dto.BankDetailsDto;
import com.spotseeker.copliot.model.BankDetails;
import com.spotseeker.copliot.repository.BankDetailsRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/bank-details")
@RequiredArgsConstructor
@Slf4j
public class BankDetailsController {

    private final BankDetailsRepository bankDetailsRepository;

    @PostMapping("/create")
    public ResponseEntity<BankDetailsDto> createBankDetails(
            Authentication authentication,
            @Valid @RequestBody BankDetailsDto dto) {
        BankDetails entity = BankDetails.builder()
                .bankName(dto.getBankName())
                .partnerId(Long.parseLong(authentication.getName()))
                .accountNumber(dto.getAccountNumber())
                .accountName(dto.getAccountName())
                .branch(dto.getBranch())
                .build();

        BankDetails saved = bankDetailsRepository.save(entity);

        BankDetailsDto response = new BankDetailsDto(
                saved.getId(),
                saved.getBankName(),
                saved.getPartnerId(),
                saved.getAccountNumber(),
                saved.getAccountName(),
                saved.getBranch()
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public ResponseEntity<List<BankDetailsDto>> getBankDetailsByPartner(Authentication authentication) {
        Long partnerId = Long.parseLong(authentication.getName());
        List<BankDetails> details = bankDetailsRepository.findByPartnerId(partnerId);

        if (details.isEmpty()) {
            return ResponseEntity.noContent().build();
        }

        List<BankDetailsDto> dtos = details.stream()
                .map(b -> new BankDetailsDto(
                        b.getId(),
                        b.getBankName(),
                        b.getPartnerId(),
                        b.getAccountNumber(),
                        b.getAccountName(),
                        b.getBranch()
                ))
                .toList();

        return ResponseEntity.ok(dtos);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteBankDetailsByPartner(Authentication authentication, @PathVariable Long id) {
        Long partnerId = Long.parseLong(authentication.getName());

        return bankDetailsRepository.findById(id)
                .map(bankDetails -> {
                    if (!bankDetails.getPartnerId().equals(partnerId)) {
                        log.warn("Partner {} attempted to delete bank details belonging to another partner: {}", partnerId, bankDetails.getPartnerId());
                        return new ResponseEntity<Void>(HttpStatus.NOT_FOUND);
                    }

                    bankDetailsRepository.delete(bankDetails);
                    log.info("Bank details with ID {} successfully deleted by partner {}", id, partnerId);

                    return new ResponseEntity<Void>(HttpStatus.OK);
                })
                .orElse(new ResponseEntity<Void>(HttpStatus.NOT_FOUND)); // Resource ID not found
    }
}