package com.spotseeker.copliot.model;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "bank_details")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class BankDetails {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;


    private Long partnerId;
    private String accountNumber;
    private String accountName;
    private String bankName;
    private String branch;
}