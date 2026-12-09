package com.spectest.web.presentation;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.spectest.web.persistence.AppUser;
import com.spectest.web.service.UserService;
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
class AdminControllerTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    UserService userService;

    @Test
    void enforcesAdminRbacAndAllowsUserToggleAndBackupCheck() throws Exception {
        mockMvc.perform(get("/admin").with(user("demo@spectest.local").roles("USER")))
            .andExpect(status().isForbidden());

        mockMvc.perform(get("/admin").with(user("admin@spectest.local").roles("ADMIN")))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("Administration")))
            .andExpect(content().string(not(containsString("SPECTEST_LLM_API_KEY"))));

        AppUser demo = userService.getByEmail("demo@spectest.local");
        mockMvc.perform(post("/admin/users/" + demo.getId() + "/toggle")
                .with(user("admin@spectest.local").roles("ADMIN"))
                .with(csrf()))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/admin"));

        mockMvc.perform(post("/admin/backup")
                .with(user("admin@spectest.local").roles("ADMIN"))
                .with(csrf()))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/admin"));
    }
}
