package com.spotseeker.copliot.service;

import com.spotseeker.copliot.dto.*;
import com.spotseeker.copliot.exception.ResourceNotFoundException;
import com.spotseeker.copliot.model.Coordinator;
import com.spotseeker.copliot.model.Partner;
import com.spotseeker.copliot.model.RefreshToken;
import com.spotseeker.copliot.model.User;
import com.spotseeker.copliot.repository.CoordinatorRepository;
import com.spotseeker.copliot.repository.PartnerRepository;
import com.spotseeker.copliot.repository.UserRepository;
import com.spotseeker.copliot.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PartnerRepository partnerRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final RefreshTokenService refreshTokenService;
    private final OtpService otpService;
    private final CoordinatorRepository coordinatorRepository;
    private final SpotSeekerApiService_user spotSeekerApiServiceUser;
    private final HelperFunction helperFunction;

    @Transactional
    public LoginResponseDto register(RegisterRequestDto request) {
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new BadCredentialsException("Email already exists");
        }

        if (userRepository.existsByMobile(request.getMobile())) {
            throw new BadCredentialsException("Mobile number already exists");
        }

        User user = new User();
        user.setEmail(request.getEmail());
        user.setMobile(request.getMobile());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setUserType(User.UserType.PARTNER);
        user.setStatus(User.UserStatus.PENDING);
        user.setProfileComplete(false);
        user.setMobileVerified(false);

        user = userRepository.save(user);

        // Create empty partner profile
        Partner partner = new Partner();
        partner.setUser(user);
        partnerRepository.save(partner);

        String accessToken = jwtTokenProvider.generateToken(user.getId(), user.getEmail(), user.getUserType().name());
        RefreshToken refreshToken = refreshTokenService.createRefreshToken(user);

        return LoginResponseDto.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken.getToken())
                .user(LoginResponseDto.UserDto.builder()
                        .id(user.getId().toString())
                        .email(user.getEmail())
                        .mobile(user.getMobile())
                        .userType(user.getUserType().name().toLowerCase())
                        .status(user.getStatus().name().toLowerCase())
                        .profileComplete(user.getProfileComplete())
                        .build())
                .build();
    }

    public LoginResponseDto login(LoginRequestDto request) {
        log.info("=== LOGIN ATTEMPT START ===");
        log.info("Email: {}", request.getEmail());

        // Step 1: Call external API
        Map<String, Object> login_response = spotSeekerApiServiceUser.userLogin(request.getEmail(), request.getPassword());
        log.debug("Raw API response: {}", login_response);

        // Extract and log API code
        String apiCode = helperFunction.extractString(login_response, "code");
        log.info("API response code: {}", apiCode);

        if (!Objects.equals(apiCode, "200")) {
            log.warn("API login failed. Code: {}, Response: {}", apiCode, login_response);
            throw new BadCredentialsException("Invalid credentials");
        }

        log.info("API login successful. Proceeding to user sync.");

        // Step 2: Find or create user
        Optional<User> userOptional = userRepository.findByEmail(request.getEmail());
        User user;

        if (userOptional.isPresent()) {
            user = userOptional.get();
            log.info("User found in DB. ID: {}, Email: {}", user.getId(), user.getEmail());
        } else {
            log.info("User not in DB. Creating new user from API response.");

            String idStr = helperFunction.extractNestedString(login_response, "data", "id");
            String email = helperFunction.extractNestedString(login_response, "data", "email");
            String phone = Optional.ofNullable(helperFunction.extractNestedString(login_response, "data", "phone_no"))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .orElseGet(() -> String.valueOf(1000000000L + new java.util.Random().nextLong(9000000000L)));
            String name = helperFunction.extractNestedString(login_response, "data", "name");
            String userTypeStr = helperFunction.extractNestedString(login_response, "data", "role");

            log.debug("Extracted from API -> id: {}, email: {}, phone: {}, name: {}, type: {}",
                    idStr, email, phone, name, userTypeStr);

            if (idStr == null || email == null) {
                log.error("Missing required fields in API response: id={}, email={}", idStr, email);
                throw new IllegalStateException("Invalid API response: missing user data");
            }

            user = new User();
            user.setId(Long.parseLong(idStr.trim()));
            user.setEmail(email);
            user.setMobile(phone);
            user.setPassword(passwordEncoder.encode(request.getPassword()));
            user.setName(name);
            user.setUserType(helperFunction.userTypeFromString(userTypeStr));
            user.setStatus(User.UserStatus.APPROVED);
            user.setMobileVerified(true);
            user.setProfileComplete(false);

            user = userRepository.save(user);
            log.info("New user saved. ID: {}", user.getId());

            // Create Partner
            Partner partner = new Partner();
            partner.setUser(user);
            partner.setBusinessEmail(email);
            partner.setOrganizerMobile(phone);
            partnerRepository.save(partner);
            log.info("Partner profile created for user ID: {}", user.getId());
        }

        // Step 3: Password check
        boolean passwordMatches = passwordEncoder.matches(request.getPassword(), user.getPassword());
        log.info("Password match check: {}", passwordMatches ? "SUCCESS" : "FAILED");

        if (!passwordMatches) {
            log.warn("Password mismatch for user: {}", user.getEmail());
            throw new BadCredentialsException("Invalid credentials");
        }

        // Step 4: Generate tokens
        String accessToken = jwtTokenProvider.generateToken(user.getId(), user.getEmail(), user.getUserType().name());
        RefreshToken refreshToken = refreshTokenService.createRefreshToken(user);

        log.info("Tokens generated. Access token issued for user ID: {}", user.getId());

        // Step 5: Build response
        LoginResponseDto response = LoginResponseDto.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken.getToken())
                .spotseekerToken(helperFunction.extractNestedString(login_response, "data", "token"))
                .user(LoginResponseDto.UserDto.builder()
                        .id(user.getId().toString())
                        .email(user.getEmail())
                        .mobile(user.getMobile())
                        .userType(user.getUserType().name().toLowerCase())
                        .status(user.getStatus().name().toLowerCase())
                        .profileComplete(user.getProfileComplete())
                        .loggedInBefore(user.getLoggedInBefore() != null ? user.getLoggedInBefore().toString() : "false")
                        .build())
                .build();

        // Step 6: Async update
        final User finalUser = user; // for lambda
        CompletableFuture.runAsync(() -> {
            log.debug("Async: Updating loggedInBefore for user ID: {}", finalUser.getId());
            finalUser.setLoggedInBefore(true);
            userRepository.save(finalUser);
        });

        log.info("=== LOGIN SUCCESSFUL ===");
        return response;
    }

    public RefreshTokenResponseDto refreshToken(RefreshTokenRequestDto request) {
        RefreshToken refreshToken = refreshTokenService.findByToken(request.getRefreshToken())
                .orElseThrow(() -> new ResourceNotFoundException("Refresh token not found"));

        refreshTokenService.verifyExpiration(refreshToken);

        User user = refreshToken.getUser();
        String accessToken = jwtTokenProvider.generateToken(user.getId(), user.getEmail(), user.getUserType().name());

        return new RefreshTokenResponseDto(accessToken);
    }

    public VerifyMobileResponseDto verifyMobile(VerifyMobileDto request) {
        // Verify OTP using existing OTP service
        boolean verified = otpService.verifyOtpCode(request.getMobile(), request.getOtp());

        if (!verified) {
            throw new BadCredentialsException("Invalid OTP");
        }

        // Update user mobile verification status
        User user = userRepository.findByMobile(request.getMobile())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        user.setMobileVerified(true);
        userRepository.save(user);

        // Generate temporary token
        String tempToken = jwtTokenProvider.generateToken(user.getId(), user.getEmail(), user.getUserType().name());

        return VerifyMobileResponseDto.builder()
                .verified(true)
                .tempToken(tempToken)
                .build();
    }

    @Transactional
    public LoginResponseDto registerAdmin(RegisterRequestDto request) {
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new BadCredentialsException("Email already exists");
        }

        if (userRepository.existsByMobile(request.getMobile())) {
            throw new BadCredentialsException("Mobile number already exists");
        }

        User user = new User();
        user.setEmail(request.getEmail());
        user.setMobile(request.getMobile());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setUserType(User.UserType.ADMIN);
        user.setStatus(User.UserStatus.APPROVED);
        user.setProfileComplete(true);
        user.setMobileVerified(true);

        user = userRepository.save(user);

        String accessToken = jwtTokenProvider.generateToken(user.getId(), user.getEmail(), user.getUserType().name());
        RefreshToken refreshToken = refreshTokenService.createRefreshToken(user);

        return LoginResponseDto.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken.getToken())
                .user(LoginResponseDto.UserDto.builder()
                        .id(user.getId().toString())
                        .email(user.getEmail())
                        .mobile(user.getMobile())
                        .userType(user.getUserType().name().toLowerCase())
                        .status(user.getStatus().name().toLowerCase())
                        .profileComplete(user.getProfileComplete())
                        .build())
                .build();
    }

    @Transactional
    public LoginResponseDto registerCoordinator(RegisterRequestDto request, Long managerId, Long eventId) {
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new BadCredentialsException("Email already exists");
        }

        User user = new User();
        user.setEmail(request.getEmail());
        user.setMobile(request.getMobile());
        user.setName(request.getName());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setUserType(User.UserType.COORDINATOR);
        user.setStatus(User.UserStatus.APPROVED);
        user.setProfileComplete(true);
        user.setMobileVerified(true);

        user = userRepository.save(user);

        Coordinator coordinator = new Coordinator();
        coordinator.setUserId(user.getId());
        coordinator.setManagerId(managerId);
        coordinator.setEventId(eventId);

        coordinator = coordinatorRepository.save(coordinator);

        return LoginResponseDto.builder()
                .user(LoginResponseDto.UserDto.builder()
                        .id(user.getId().toString())
                        .email(user.getEmail())
                        .mobile(user.getMobile())
                        .userType(user.getUserType().name().toLowerCase())
                        .status(user.getStatus().name().toLowerCase())
                        .profileComplete(user.getProfileComplete())
                        .build())
                .build();
    }


}