package com.spotseeker.copliot.model;

import jakarta.persistence.*;
import lombok.*;

import java.util.List;

@Entity
@Table(name = "page", uniqueConstraints = @UniqueConstraint(columnNames = "page_key"))
@Getter @Setter @NoArgsConstructor
public class Page {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "page_key", nullable = false, unique = true, length = 100)
    @Enumerated(EnumType.STRING)
    private PageKey key;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(length = 255)
    private List<String> frontEndPaths;

    @Column(length = 255)
    private List<String> backEndPaths;

    public Page(PageKey key) {
        this.key = key;
        this.name = key.getDisplayName();
        this.frontEndPaths = key.getFrontEndPaths();
        this.backEndPaths = key.getBackEndPaths();
    }
}