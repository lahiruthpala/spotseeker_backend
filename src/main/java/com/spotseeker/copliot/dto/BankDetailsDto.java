package com.spotseeker.copliot.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class BankDetailsDto {

    private Long id;
    private String bankName;
    private Long partnerId;
    private String accountNumber;
    private String accountName;
    private String branch;

}

