package com.spotseeker.copliot.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "events")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Event {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "partner_id", nullable = false)
    private Partner partner;

    @Column(nullable = false)
    private String name;

    private String organizer;

    private String manager;

    @Column(name = "venue_id")
    private String venueId;

    @Column(name = "start_date")
    private String startDate; // "2025-10-28 12:00"

    @Column(name = "end_date")
    private String endDate; // "2025-10-28 18:00"

    private String status; // "draft", "pending", "ongoing", "complete", "presale", "soldout", "cancelled", "closed", "postponed"

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    private String type; // "sport", "concert", etc.

    @Column(name = "banner_img")
    private String bannerImg; // S3 URL

    @Column(name = "thumbnail_img")
    private String thumbnailImg; // S3 URL

    @Column(columnDefinition = "TEXT")
    private String description;

    private Boolean featured = false;

    private String message;

    private String uid;

    @Column(name = "free_seating")
    private Boolean freeSeating = true;

    @Column(name = "sub_type")
    private String subType;

    @Column(name = "json_desc", columnDefinition = "TEXT")
    private String jsonDesc; // JSON description from external API

    @Column(name = "handling_cost")
    private String handlingCost;

    @Column(name = "handling_cost_perc")
    private Boolean handlingCostPerc = false;

    private String currency = "LKR";

    @Column(name = "invitation_feature")
    private Boolean invitationFeature = false;

    @Column(name = "addons_feature")
    private Boolean addonsFeature = false;

    @Column(name = "invitation_count")
    private String invitationCount;

    @Column(name = "trailer_url")
    private String trailerUrl;

    @Column(name = "analytics_ids", columnDefinition = "TEXT")
    private String analyticsIds; // JSON array as string

    @Column(name = "external_event_id")
    private String externalEventId; // ID from uatapi.spotseeker.lk

    // Field-level approval tracking
    @Column(name = "name_approved")
    private Boolean nameApproved = false;

    @Column(name = "organizer_approved")
    private Boolean organizerApproved = false;

    @Column(name = "venue_approved")
    private Boolean venueApproved = false;

    @Column(name = "date_approved")
    private Boolean dateApproved = false;

    @Column(name = "type_approved")
    private Boolean typeApproved = false;

    @Column(name = "sub_type_approved")
    private Boolean subTypeApproved = false;

    @Column(name = "description_approved")
    private Boolean descriptionApproved = false;

    @Column(name = "banner_img_approved")
    private Boolean bannerImgApproved = false;

    @Column(name = "thumbnail_img_approved")
    private Boolean thumbnailImgApproved = false;

    @Column(name = "trailer_url_approved")
    private Boolean trailerUrlApproved = false;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "reviewed_by")
    private Long reviewedBy;

    @Column(name = "rejection_reason", columnDefinition = "TEXT")
    private String rejectionReason=null;

    @Column(name = "rejected_fields", columnDefinition = "TEXT")
    private String rejectedFields; // JSON array of field names that need to be resolved

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        if (status == null) {
            status = "pending";
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    /**
     * Check if all required fields are approved
     */
    public boolean areAllFieldsApproved() {
        return Boolean.TRUE.equals(nameApproved) &&
               Boolean.TRUE.equals(organizerApproved) &&
               Boolean.TRUE.equals(venueApproved) &&
               Boolean.TRUE.equals(dateApproved) &&
               Boolean.TRUE.equals(typeApproved) &&
               Boolean.TRUE.equals(subTypeApproved) &&
               Boolean.TRUE.equals(descriptionApproved) &&
               Boolean.TRUE.equals(bannerImgApproved) &&
               Boolean.TRUE.equals(thumbnailImgApproved);
    }

    /**
     * Reset all field approvals (when partner resubmits after changes)
     */
    public void resetFieldApprovals() {
        this.nameApproved = false;
        this.organizerApproved = false;
        this.venueApproved = false;
        this.dateApproved = false;
        this.typeApproved = false;
        this.subTypeApproved = false;
        this.descriptionApproved = false;
        this.bannerImgApproved = false;
        this.thumbnailImgApproved = false;
        this.trailerUrlApproved = false;
    this.status = "pending";
        this.reviewedAt = null;
        this.reviewedBy = null;
    }
}
