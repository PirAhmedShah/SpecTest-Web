package com.spectest.web.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "generated_test")
public class GeneratedTest {

    public enum CompileStatus {
        GENERATED, COMPILED, FAILED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "gen_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "inv_id", nullable = false)
    private Invariant invariant;

    @Column(name = "relative_path", nullable = false, length = 500)
    private String relativePath;

    @Column(name = "template_version", nullable = false, length = 20)
    private String templateVersion = "1.0";

    @Enumerated(EnumType.STRING)
    @Column(name = "compile_status", nullable = false, length = 20)
    private CompileStatus compileStatus = CompileStatus.GENERATED;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public Long getId() {
        return id;
    }

    public Invariant getInvariant() {
        return invariant;
    }

    public void setInvariant(Invariant invariant) {
        this.invariant = invariant;
    }

    public String getRelativePath() {
        return relativePath;
    }

    public void setRelativePath(String relativePath) {
        this.relativePath = relativePath;
    }

    public String getTemplateVersion() {
        return templateVersion;
    }

    public void setTemplateVersion(String templateVersion) {
        this.templateVersion = templateVersion;
    }

    public CompileStatus getCompileStatus() {
        return compileStatus;
    }

    public void setCompileStatus(CompileStatus compileStatus) {
        this.compileStatus = compileStatus;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
