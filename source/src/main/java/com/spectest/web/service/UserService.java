package com.spectest.web.service;

import com.spectest.web.persistence.AppUser;
import com.spectest.web.persistence.AppUserRepository;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private static final int MIN_PASSWORD_LENGTH = 10;

    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(AppUserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public AppUser registerUser(String email, String displayName, String rawPassword) {
        if (email == null || email.isBlank() || !email.contains("@")) {
            throw new ValidationException("A valid email address is required.");
        }
        if (displayName == null || displayName.isBlank()) {
            throw new ValidationException("Display name is required.");
        }
        if (rawPassword == null || rawPassword.length() < MIN_PASSWORD_LENGTH) {
            throw new ValidationException("Password must be at least " + MIN_PASSWORD_LENGTH + " characters long.");
        }
        if (userRepository.existsByEmailIgnoreCase(email.trim())) {
            throw new ValidationException("An account with this email already exists.");
        }

        AppUser user = new AppUser();
        user.setEmail(email.trim().toLowerCase());
        user.setDisplayName(displayName.trim());
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setRole(AppUser.Role.USER);
        user.setActive(true);
        return userRepository.save(user);
    }

    @Transactional(readOnly = true)
    public AppUser getByEmail(String email) {
        return userRepository.findByEmailIgnoreCase(email)
            .orElseThrow(() -> new ValidationException("User not found."));
    }

    @Transactional(readOnly = true)
    public List<AppUser> findAll() {
        return userRepository.findAll(Sort.by(Sort.Direction.ASC, "id"));
    }

    @Transactional(readOnly = true)
    public List<AppUser> listAllUsers() {
        return findAll();
    }

    @Transactional
    public AppUser setActive(Long userId, boolean active) {
        AppUser user = userRepository.findById(userId)
            .orElseThrow(() -> new NotFoundException("User not found."));
        user.setActive(active);
        return userRepository.save(user);
    }

    @Transactional
    public AppUser toggleUserActive(Long targetUserId, Long currentAdminId) {
        if (targetUserId == null) {
            throw new ValidationException("User ID is required.");
        }
        if (targetUserId.equals(currentAdminId)) {
            throw new ValidationException("Administrators cannot deactivate their own account.");
        }
        AppUser user = userRepository.findById(targetUserId)
            .orElseThrow(() -> new NotFoundException("User not found."));
        user.setActive(!user.isActive());
        return userRepository.save(user);
    }
}
