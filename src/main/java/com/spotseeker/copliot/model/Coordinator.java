package com.spotseeker.copliot.model;

import jakarta.persistence.*;
import lombok.*;

import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "coordinator",
        uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "context"}))
@Getter @Setter @NoArgsConstructor
public class Coordinator {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    private Long eventId;

    @Column(name = "manager_id", nullable = false)
    private Long managerId;

    @ManyToMany
    @JoinTable(
            name = "coordinator_page",
            joinColumns = @JoinColumn(name = "coordinator_id"),
            inverseJoinColumns = @JoinColumn(name = "page_id")
    )
    private Set<Page> accessiblePages = new HashSet<>();  // Renamed!

    // Helper methods
    public void grantPage(Page page) {
        this.accessiblePages.add(page);
    }

    public void revokePage(Page page) {
        this.accessiblePages.remove(page);
    }

    public boolean hasPage(String pageKey) {
        return accessiblePages.stream()
                .anyMatch(p -> p.getKey().equals(pageKey));
    }
}