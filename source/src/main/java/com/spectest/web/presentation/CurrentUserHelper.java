package com.spectest.web.presentation;

import com.spectest.web.persistence.AppUser;
import com.spectest.web.service.UserService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

@Component
public class CurrentUserHelper {

    private final UserService userService;

    public CurrentUserHelper(UserService userService) {
        this.userService = userService;
    }

    public AppUser resolveUser(Authentication authentication) {
        return userService.getByEmail(authentication.getName());
    }

    public boolean isAdmin(Authentication authentication) {
        if (authentication == null) {
            return false;
        }
        return authentication.getAuthorities().stream()
            .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }
}
