package com.spectest.web.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.spectest.web.persistence.AppUser;
import com.spectest.web.persistence.Requirement;
import com.spectest.web.persistence.Workspace;
import com.spectest.web.persistence.WorkspaceRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class RequirementServiceTest {

    @Autowired
    RequirementService requirementService;

    @Autowired
    UserService userService;

    @Autowired
    WorkspaceRepository workspaceRepository;

    private Workspace createWorkspace(AppUser owner) {
        Workspace ws = new Workspace();
        ws.setOwner(owner);
        ws.setName("Req Test WS");
        ws.setRootPath("/tmp/req-ws");
        ws.setSourceHash("a".repeat(64));
        ws.setState(Workspace.State.PARSED);
        return workspaceRepository.save(ws);
    }

    @Test
    void assignsSequentialKeysWithoutReusingDeletedKeys() {
        AppUser owner = userService.getByEmail("demo@spectest.local");
        Workspace ws = createWorkspace(owner);

        Requirement r1 = requirementService.createRequirement(
            ws.getId(), owner.getId(), false, "Title 1", "Stmt 1", "com.demo.Calc", "add(int, int)");
        Requirement r2 = requirementService.createRequirement(
            ws.getId(), owner.getId(), false, "Title 2", "Stmt 2", "com.demo.Calc", "sub(int, int)");

        assertEquals("REQ-001", r1.getExternalKey());
        assertEquals("REQ-002", r2.getExternalKey());

        requirementService.deleteRequirement(r1.getId(), owner.getId(), false);
        Requirement r3 = requirementService.createRequirement(
            ws.getId(), owner.getId(), false, "Title 3", "Stmt 3", "com.demo.Calc", "mul(int, int)");
        assertEquals("REQ-003", r3.getExternalKey());
    }

    @Test
    void rejectsUnauthorizedMutationsAndBlankFields() {
        AppUser owner = userService.getByEmail("demo@spectest.local");
        AppUser other = userService.registerUser("req-other@test.local", "Other", "SecurePass123!");
        Workspace ws = createWorkspace(owner);

        assertThrows(ResourceAccessException.class, () ->
            requirementService.createRequirement(ws.getId(), other.getId(), false, "T", "S", "C", "M"));
        assertThrows(ValidationException.class, () ->
            requirementService.createRequirement(ws.getId(), owner.getId(), false, " ", "S", "C", "M"));
    }
}
