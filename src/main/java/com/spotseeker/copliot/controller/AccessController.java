package com.spotseeker.copliot.controller;

import com.spotseeker.copliot.dto.PagePermissionRequest;
import com.spotseeker.copliot.model.Page;
import com.spotseeker.copliot.service.AccessService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/api/access")
@RequiredArgsConstructor
public class AccessController {

    private final AccessService accessService;

    @GetMapping("/pages")
    public List<Page> getAllPages() {
        return accessService.getAllPages();
    }

    @GetMapping("/assigned")
    public Set<Page> getAssignedPages(
            @RequestParam Long userId,
            @RequestParam(required = false) Long eventId) {
        return accessService.getAssignedPages(userId, eventId);
    }

    @PostMapping("/grant")
    public ResponseEntity<String> grantPages(
            Authentication authentication,
            @RequestParam Long userId,
            @RequestParam(required = false) Long eventId,//Event ID can be -1 for global access
            @RequestBody PagePermissionRequest request) {
        Long adminId = Long.parseLong(authentication.getName());
        accessService.assignPages(userId, eventId, request, adminId);
        return ResponseEntity.ok("Pages granted successfully");
    }

    @GetMapping("/check")
    public boolean checkAccess(
            @RequestParam Long userId,
            @RequestParam(required = false) Long eventId,
            @RequestParam String pageKey) {
        return accessService.hasAccess(userId, eventId, pageKey);
    }
}