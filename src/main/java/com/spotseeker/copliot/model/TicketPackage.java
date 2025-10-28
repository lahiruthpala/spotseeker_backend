package com.spotseeker.copliot.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "ticket_packages")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class TicketPackage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "event_id", nullable = false)
    private Event event;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @Column(name = "release_count", nullable = false)
    private Integer releaseCount;

    @Column(name = "sold_count")
    private Integer soldCount = 0;

    @Column(name = "start_date_time", nullable = false)
    private LocalDateTime startDateTime;

    @Column(name = "end_date_time", nullable = false)
    private LocalDateTime endDateTime;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private TicketStatus status = TicketStatus.PENDING_APPROVAL;

    @Column(name = "external_package_id")
    private String externalPackageId;

    // Field-level approval tracking
    @Column(name = "name_approved")
    private Boolean nameApproved = false;

    @Column(name = "price_approved")
    private Boolean priceApproved = false;

    @Column(name = "release_count_approved")
    private Boolean releaseCountApproved = false;

    @Column(name = "datetime_approved")
    private Boolean dateTimeApproved = false;

    @Column(name = "admin_review_notes", columnDefinition = "TEXT")
    private String adminReviewNotes;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "reviewed_by")
    private Long reviewedBy;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public enum TicketStatus {
        PENDING_APPROVAL,  // Initial state when created
        ACTIVE,            // All fields approved by admin
        REQUIRES_CHANGES,  // Some fields not approved
        INACTIVE           // Package expired or deactivated
    }

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public Integer getAvailableCount() {
        return releaseCount - soldCount;
    }

    /**
     * Check if all required fields are approved
     */
    public boolean areAllFieldsApproved() {
        return Boolean.TRUE.equals(nameApproved) &&
               Boolean.TRUE.equals(priceApproved) &&
               Boolean.TRUE.equals(releaseCountApproved) &&
               Boolean.TRUE.equals(dateTimeApproved);
    }

    /**
     * Reset all field approvals (when partner resubmits after changes)
     */
    public void resetFieldApprovals() {
        this.nameApproved = false;
        this.priceApproved = false;
        this.releaseCountApproved = false;
        this.dateTimeApproved = false;
        this.status = TicketStatus.PENDING_APPROVAL;
        this.reviewedAt = null;
        this.reviewedBy = null;
    }
}
