package com.spectest.web.importer;

import com.spectest.web.service.ValidationException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Salvaged Legacy ZIP Extraction Utility (SCD Ch. 6 — Legacy Code & Salvaging).
 *
 * Origin: Adapted from a minimal pre-2018 Java 8 archive utility (MIT-licensed teaching snippet)
 * that originally lacked Zip-Slip path traversal checks, entry-count caps, and zip-bomb byte caps.
 *
 * Characterisation tests in {@code LegacyZipExtractorCharacterizationTest} lock down its baseline
 * extraction behaviour before and after the security and maintainability refactorings.
 */
public class LegacyZipExtractor {

    private final long maxExtractedBytes;
    private final int maxEntries;

    public LegacyZipExtractor(long maxExtractedBytes, int maxEntries) {
        this.maxExtractedBytes = maxExtractedBytes;
        this.maxEntries = maxEntries;
    }

    public ExtractionSummary extract(InputStream zipStream, Path targetDir) throws IOException {
        Path normalizedRoot = targetDir.toAbsolutePath().normalize();
        Files.createDirectories(normalizedRoot);

        int entryCount = 0;
        long totalBytes = 0;
        byte[] buffer = new byte[8192];

        try (ZipInputStream zis = new ZipInputStream(zipStream)) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                entryCount++;
                if (entryCount > maxEntries) {
                    throw new ValidationException("ZIP archive exceeds maximum allowed entries (" + maxEntries + ").");
                }
                totalBytes = extractSingleEntry(zis, entry, normalizedRoot, buffer, totalBytes);
                zis.closeEntry();
            }
        }
        return new ExtractionSummary(entryCount, totalBytes, normalizedRoot);
    }

    private long extractSingleEntry(
            ZipInputStream zis,
            ZipEntry entry,
            Path normalizedRoot,
            byte[] buffer,
            long currentTotal) throws IOException {
        Path resolvedPath = resolveSafeTarget(normalizedRoot, entry.getName());
        if (entry.isDirectory()) {
            Files.createDirectories(resolvedPath);
            return currentTotal;
        }
        ensureParentDirectory(resolvedPath);
        return copyBounded(zis, resolvedPath, buffer, currentTotal);
    }

    private void ensureParentDirectory(Path targetFile) throws IOException {
        Path parent = targetFile.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
    }

    /**
     * Refactoring #1 (Extract Method + Guard Clause): Prevents Zip-Slip path traversal attacks.
     */
    Path resolveSafeTarget(Path normalizedRoot, String entryName) {
        if (entryName == null || entryName.isBlank()) {
            throw new ValidationException("ZIP contains an empty entry name.");
        }
        Path resolved = normalizedRoot.resolve(entryName).normalize();
        if (!resolved.startsWith(normalizedRoot)) {
            throw new ValidationException("Blocked Zip-Slip path traversal attempt: " + entryName);
        }
        return resolved;
    }

    /**
     * Refactoring #2 (Extract Method): Enforces cumulative extracted byte limit against zip bombs.
     */
    private long copyBounded(ZipInputStream zis, Path targetFile, byte[] buffer, long currentTotal) throws IOException {
        long runningTotal = currentTotal;
        try (var out = Files.newOutputStream(targetFile)) {
            int read;
            while ((read = zis.read(buffer)) != -1) {
                runningTotal += read;
                if (runningTotal > maxExtractedBytes) {
                    throw new ValidationException(
                        "Extracted ZIP size exceeds limit of " + maxExtractedBytes + " bytes.");
                }
                out.write(buffer, 0, read);
            }
        }
        return runningTotal;
    }

    public record ExtractionSummary(int entryCount, long totalBytes, Path rootDirectory) {
    }
}
