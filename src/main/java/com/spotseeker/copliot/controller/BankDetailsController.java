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
                saved.getBankName(),
                saved.getPartnerId(),
                saved.getAccountNumber(),
                saved.getAccountName(),
                saved.getBranch()
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public ResponseEntity<BankDetailsDto> getBankDetailsByPartner(Authentication authentication) {
        return bankDetailsRepository.findByPartnerId(Long.parseLong(authentication.getName()))
                .map(b -> new BankDetailsDto(
                        b.getBankName(),
                        b.getPartnerId(),
                        b.getAccountNumber(),
                        b.getAccountName(),
                        b.getBranch()
                ))
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.status(HttpStatus.NOT_FOUND).build());
    }



}