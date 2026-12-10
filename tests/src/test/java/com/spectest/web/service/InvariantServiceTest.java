package com.spectest.web.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.spectest.web.persistence.AppUser;
import com.spectest.web.persistence.Invariant;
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
class InvariantServiceTest {

    @Autowired
    InvariantService invariantService;

    @Autowired
    RequirementService requirementService;

    @Autowired
    UserService userService;

    @Autowired
    WorkspaceRepository workspaceRepository;

    @Test
    void enforcesLifecycleAndManualOnlyApprovalGuard() {
        AppUser owner = userService.getByEmail("demo@spectest.local");
        Workspace ws = new Workspace();
        ws.setOwner(owner);
        ws.setName("Inv Test WS");
        ws.setRootPath("/tmp/nonexistent-inv-ws");
        ws.setSourceHash("b".repeat(64));
        ws.setState(Workspace.State.PARSED);
        ws = workspaceRepository.save(ws);

        Requirement req = requirementService.createRequirement(
            ws.getId(), owner.getId(), false, "Non-negative", "Result >= 0", "com.demo.Calc", "add(int, int)");

        Invariant draft = invariantService.createManualInvariant(
            req.getId(), owner.getId(), false,
            Invariant.PropertyType.NUMERIC_RANGE,
            "{\"min\": 0, \"max\": 1000}",
            "Must stay bounded"
        );
        assertEquals(Invariant.Status.DRAFT, draft.getStatus());

        assertThrows(ValidationException.class, () ->
            invariantService.reviewInvariant(draft.getId(), owner.getId(), false, Invariant.Status.DRAFT));

        Invariant approved = invariantService.reviewInvariant(
            draft.getId(), owner.getId(), false, Invariant.Status.APPROVED);
        assertEquals(Invariant.Status.APPROVED, approved.getStatus());
        assertEquals(owner.getId(), approved.getReviewedBy().getId());

        Invariant manual = invariantService.createManualInvariant(
            req.getId(), owner.getId(), false,
            Invariant.PropertyType.MANUAL_ONLY,
            "{}",
            "Manual verification"
        );
        assertEquals(Invariant.Status.MANUAL_ONLY, manual.getStatus());
        assertThrows(ValidationException.class, () ->
            invariantService.reviewInvariant(manual.getId(), owner.getId(), false, Invariant.Status.APPROVED));
    }

    @Test
    void rejectsMalformedJsonAndBlankRationale() {
        AppUser owner = userService.getByEmail("demo@spectest.local");
        Workspace ws = new Workspace();
        ws.setOwner(owner);
        ws.setName("Inv Validation WS");
        ws.setRootPath("/tmp/nonexistent-inv-ws2");
        ws.setSourceHash("c".repeat(64));
        ws.setState(Workspace.State.PARSED);
        ws = workspaceRepository.save(ws);

        Requirement req = requirementService.createRequirement(
            ws.getId(), owner.getId(), false, "Title", "Stmt", "com.demo.Calc", "add(int, int)");

        assertThrows(ValidationException.class, () ->
            invariantService.createManualInvariant(
                req.getId(), owner.getId(), false, Invariant.PropertyType.NUMERIC_RANGE, "{bad-json", "Rationale"));
        assertThrows(ValidationException.class, () ->
            invariantService.createManualInvariant(
                req.getId(), owner.getId(), false, Invariant.PropertyType.NUMERIC_RANGE, "{\"min\":0,\"max\":1}", "  "));
    }
}
