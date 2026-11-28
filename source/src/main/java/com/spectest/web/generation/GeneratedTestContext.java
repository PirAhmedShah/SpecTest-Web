package com.spectest.web.generation;

import com.spectest.web.parser.JavaAstInventoryService;
import com.spectest.web.persistence.Invariant;
import com.spectest.web.persistence.Requirement;
import com.spectest.web.service.ValidationException;

public record GeneratedTestContext(
    Requirement requirement,
    Invariant invariant,
    JavaAstInventoryService.MethodSignature method,
    int sampleCount,
    String generatedPackage,
    String generatedClassName
) {
    public static final int MIN_SAMPLES = 10;
    public static final int MAX_SAMPLES = 500;
    public static final int DEFAULT_SAMPLES = 100;

    public GeneratedTestContext {
        if (sampleCount < MIN_SAMPLES || sampleCount > MAX_SAMPLES) {
            throw new ValidationException(
                "Sample count must be between " + MIN_SAMPLES + " and " + MAX_SAMPLES + ".");
        }
    }
}
