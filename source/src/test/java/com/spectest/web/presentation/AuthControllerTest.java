package com.spectest.web.presentation;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AuthControllerTest {

    @Autowired
    MockMvc mockMvc;

    @Test
    void demoAndAdminSeededAccountsLoginSuccessfully() throws Exception {
        mockMvc.perform(formLogin("/login").user("admin@spectest.local").password("AdminPass123!"))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/dashboard"));

        mockMvc.perform(formLogin("/login").user("demo@spectest.local").password("DemoUser123!"))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/dashboard"));

        mockMvc.perform(formLogin("/login").user("demo@spectest.local").password("WrongPass!"))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void enforcesCsrfAndSupportsRegistration() throws Exception {
        mockMvc.perform(get("/login")).andExpect(status().isOk());
        mockMvc.perform(get("/register")).andExpect(status().isOk());

        mockMvc.perform(post("/register")
                .param("email", "newuser@spectest.local")
                .param("displayName", "New User")
                .param("password", "StrongPassword123!"))
            .andExpect(status().isForbidden());

        mockMvc.perform(post("/register")
                .with(csrf())
                .param("email", "newuser@spectest.local")
                .param("displayName", "New User")
                .param("password", "StrongPassword123!"))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/login?registered"));
    }
}
