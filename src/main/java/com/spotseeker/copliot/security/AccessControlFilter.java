//package com.spotseeker.copliot.security;
//
//import com.spotseeker.copliot.model.Page;
//import com.spotseeker.copliot.repository.PageRepository;
//import jakarta.servlet.FilterChain;
//import jakarta.servlet.ServletException;
//import jakarta.servlet.http.HttpServletRequest;
//import jakarta.servlet.http.HttpServletResponse;
//import lombok.RequiredArgsConstructor;
//import lombok.extern.slf4j.Slf4j;
//import org.springframework.core.annotation.Order;
//import org.springframework.http.HttpStatus;
//import org.springframework.security.core.context.SecurityContextHolder;
//import org.springframework.stereotype.Component;
//import org.springframework.util.AntPathMatcher;
//import org.springframework.web.filter.OncePerRequestFilter;
//
//import java.io.IOException;
//import java.util.List;
//
//@Component
//@Order(2)  // After JWT filter
//@RequiredArgsConstructor
//@Slf4j
//public class AccessControlFilter extends OncePerRequestFilter {
//
//    private final PageRepository pageRepository;
//    private final JwtTokenProvider tokenProvider;
//    private final AntPathMatcher pathMatcher = new AntPathMatcher();
//
//    @Override
//    protected void doFilterInternal(HttpServletRequest request,
//                                    HttpServletResponse response,
//                                    FilterChain filterChain)
//            throws ServletException, IOException {
//
//        String path = request.getRequestURI();
//
//        // 1. Skip public paths
//        if (isPublicPath(path)) {
//            filterChain.doFilter(request, response);
//            return;
//        }
//
//        // 2. Get JWT from header
//        String jwt = getJwtFromRequest(request);
//        if (jwt == null || !tokenProvider.validateToken(jwt)) {
//            filterChain.doFilter(request, response); // Let Spring Security handle 401
//            return;
//        }
//
//        // 3. Extract userType from JWT
//        String userType = tokenProvider.getUserTypeFromToken(jwt);
//        if (userType == null) {
//            userType = tokenProvider.getTypeFromToken(jwt); // fallback
//        }
//
//        // 4. ONLY if COORDINATOR → check path in DB
//        if (List.of("coordinator", "partner").contains(userType.toLowerCase())) {
//            boolean pathAllowed = pageRepository.findAll().stream()
//                    .anyMatch(page -> {
//                        var paths = page.getBackEndPaths();
//
//                        return paths != null && paths.stream()
//                                .anyMatch(pattern -> pathMatcher.match(pattern, path));
//                    });
//
//            if (!pathAllowed) {
//                sendForbidden(response, "Access denied: path not allowed for " + userType.toUpperCase() +" role.");
//                return;
//            }
//        }
//        // ELSE: ADMIN, PARTNER, etc. → full access
//
//        filterChain.doFilter(request, response);
//    }
//
//    private String getJwtFromRequest(HttpServletRequest request) {
//        String bearerToken = request.getHeader("Authorization");
//        if (bearerToken != null && bearerToken.startsWith("Bearer ")) {
//            return bearerToken.substring(7);
//        }
//        return null;
//    }
//
//    private boolean isPublicPath(String path) {
//        return path.startsWith("/api/auth/") ||
//                path.startsWith("/h2-console/") ||
//                path.startsWith("/error") ||
//                path.equals("/actuator/health") ||
//                path.startsWith("/public/");
//    }
//
//    private void sendForbidden(HttpServletResponse response, String message) throws IOException {
//        response.setStatus(HttpStatus.FORBIDDEN.value());
//        response.setContentType("application/json");
//        response.getWriter().write("{\"error\": \"" + message + "\"}");
//    }
//}