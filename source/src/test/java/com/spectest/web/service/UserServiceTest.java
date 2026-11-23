package com.spectest.web.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.spectest.web.persistence.AppUser;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class UserServiceTest {

    @Autowired
    UserService users;

    @Test
    void registersWithBcryptHash() {
        AppUser u = users.registerUser("New@Test.com", "New", "longpassword1");
        assertEquals("new@test.com", u.getEmail());
        assertNotEquals("longpassword1", u.getPasswordHash());
    }

    @Test
    void rejectsShortPassword() {
        assertThrows(ValidationException.class, () -> users.registerUser("a@b.com", "A", "short"));
    }

    @Test
    void rejectsDuplicateEmail() {
        assertThrows(ValidationException.class,
            () -> users.registerUser("admin@spectest.local", "Dup", "longpassword1"));
    }
}
