package com.spotseeker.copliot.service;

import com.spotseeker.copliot.dto.PagePermissionRequest;
import com.spotseeker.copliot.exception.ResourceNotFoundException;
import com.spotseeker.copliot.model.Coordinator;
import com.spotseeker.copliot.model.Page;
import com.spotseeker.copliot.model.PageKey;
import com.spotseeker.copliot.repository.CoordinatorRepository;
import com.spotseeker.copliot.repository.PageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AccessService {

    private final CoordinatorRepository coordinatorRepo;
    private final PageRepository pageRepo;

    /**
     * Check if a user has access to a specific page in a context
     */
    public boolean hasAccess(Long userId, Long eventId, String pageKeyStr) {
        if (userId == null || pageKeyStr == null || pageKeyStr.isBlank()) {
            return false;
        }

        PageKey pageKey = parsePageKey(pageKeyStr);
        boolean hasAccess = coordinatorRepo.hasPageAccess(userId, eventId, pageKey);

        // If not found AND eventId is not -1 → fallback to global (-1)
        if (!hasAccess && eventId != null && eventId != -1L) {
            hasAccess = coordinatorRepo.hasPageAccess(userId, -1L, pageKey);
        }

        return hasAccess;
    }

    //Helpers
    private PageKey parsePageKey(String key) {
        try {
            return PageKey.valueOf(key.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid page key: " + key);
        }
    }

    /**
     * Grant multiple pages to a user in a context (creates coordinator if needed)
     */
    @Transactional
    public void assignPages(Long userId, Long eventId, PagePermissionRequest request, Long adminId) {
        Coordinator coordinator = coordinatorRepo.findByUserIdAndEventId(userId, eventId)
                .or(() -> {
                    if (eventId == -1) {
                        return Optional.empty();
                    }
                    // Fallback: check for global coordinator (eventId = 0)
                    return coordinatorRepo.findByUserIdAndEventId(userId, 0L);
                })
                .orElseGet(() -> {
                    Coordinator newCoordinator = new Coordinator();
                    newCoordinator.setUserId(userId);
                    newCoordinator.setEventId(eventId != -1 ? eventId : 0L); // use 0 for global access
                    newCoordinator.setManagerId(adminId);
                    return newCoordinator;
                });

        // 2. Clear ALL current pages
        coordinator.getAccessiblePages().clear();

        // 3. Add only TRUE ones
        request.getPermissions().entrySet().stream()
                .filter(e -> Boolean.TRUE.equals(e.getValue()))
                .map(Map.Entry::getKey)
                .map(key -> pageRepo.findByKey(key)
                        .orElseThrow(() -> new ResourceNotFoundException("Access page key not found: " + key)))
                .forEach(coordinator::grantPage);

        coordinatorRepo.save(coordinator);
    }

    /**
     * Get all pages assigned to a user in context
     */
    public Set<Page> getAssignedPages(Long userId, Long eventId) {
        // 1. Try exact match: user + specific event
        Optional<Coordinator> coordinatorOpt = coordinatorRepo.findByUserIdAndEventId(userId, eventId);

        // 2. If not found AND eventId is NOT -1 → fallback to global (-1)
        if (coordinatorOpt.isEmpty() && eventId != null && eventId != -1L) {
            coordinatorOpt = coordinatorRepo.findByUserIdAndEventId(userId, -1L);
        }

        // 3. Return pages or empty set
        return coordinatorOpt
                .map(Coordinator::getAccessiblePages)
                .orElse(Set.of());
    }

    /**
     * Get all available pages (for UI dropdowns)
     */
    public List<Page> getAllPages() {
        return pageRepo.findAllByOrderByNameAsc();
    }
}