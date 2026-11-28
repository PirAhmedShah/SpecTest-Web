package com.spectest.web.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.spectest.web.persistence.AppUser;
import com.spectest.web.persistence.Workspace;
import com.spectest.web.persistence.WorkspaceRepository;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class WorkspaceServiceTest {

    @Autowired
    WorkspaceService workspaceService;

    @Autowired
    UserService userService;

    @Autowired
    WorkspaceRepository workspaceRepository;

    private byte[] buildMavenZip(String javaCode) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(bos)) {
            zos.putNextEntry(new ZipEntry("pom.xml"));
            zos.write("<project><modelVersion>4.0.0</modelVersion></project>".getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
            zos.putNextEntry(new ZipEntry("src/main/java/com/demo/Sample.java"));
            zos.write(javaCode.getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }
        return bos.toByteArray();
    }

    @Test
    void createsParsesAndEnforcesOwnership() throws Exception {
        AppUser owner = userService.getByEmail("demo@spectest.local");
        AppUser other = userService.registerUser("other-ws@test.local", "Other User", "SecurePass123!");

        byte[] zip = buildMavenZip("package com.demo; public class Sample { public int add(int a, int b) { return a + b; } }");
        Workspace ws = workspaceService.createAndImportWorkspace(owner.getId(), "Calc Workspace", zip);
        assertEquals(Workspace.State.PARSED, ws.getState());
        assertTrue(Files.isDirectory(Path.of(ws.getRootPath())));

        assertEquals(ws.getId(), workspaceService.getAccessibleWorkspace(ws.getId(), owner.getId(), false).getId());
        assertThrows(ResourceAccessException.class,
            () -> workspaceService.getAccessibleWorkspace(ws.getId(), other.getId(), false));
        assertThrows(ResourceAccessException.class,
            () -> workspaceService.getOwnedOrAdminWorkspace(ws.getId(), other.getId(), false));

        Workspace adminAccess = workspaceService.getOwnedOrAdminWorkspace(ws.getId(), other.getId(), true);
        assertEquals(ws.getId(), adminAccess.getId());
    }

    @Test
    void sharedDemoAllowsReadOnlyForUsersButRejectsMutation() {
        AppUser demo = userService.getByEmail("demo@spectest.local");
        Workspace shared = workspaceRepository.findAccessibleByUser(demo.getId()).stream()
            .filter(Workspace::isSharedDemo)
            .findFirst().orElseThrow();

        assertEquals(shared.getId(), workspaceService.getAccessibleWorkspace(shared.getId(), demo.getId(), false).getId());
        assertThrows(ResourceAccessException.class,
            () -> workspaceService.getOwnedOrAdminWorkspace(shared.getId(), demo.getId(), false));
        assertEquals(0, workspaceService.loadInventorySafely(shared).classes().size());
    }

    @Test
    void setsErrorStateOnInvalidJavaAndRejectsMissingDiskOnRescan() throws Exception {
        AppUser owner = userService.getByEmail("demo@spectest.local");
        byte[] badZip = buildMavenZip("package com.demo; public class Broken { public int f( { }");
        assertThrows(AstParseException.class,
            () -> workspaceService.createAndImportWorkspace(owner.getId(), "Broken WS", badZip));

        Workspace missingDirWs = new Workspace();
        missingDirWs.setOwner(owner);
        missingDirWs.setName("Missing Disk");
        missingDirWs.setRootPath("/tmp/nonexistent-spectest-dir-99999");
        missingDirWs.setSourceHash("0".repeat(64));
        missingDirWs.setState(Workspace.State.PARSED);
        Workspace saved = workspaceRepository.save(missingDirWs);

        assertThrows(ValidationException.class,
            () -> workspaceService.rescanWorkspace(saved.getId(), owner.getId(), false));
    }
}
