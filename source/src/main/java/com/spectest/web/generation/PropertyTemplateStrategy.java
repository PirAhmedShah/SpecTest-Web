package com.spectest.web.generation;

import com.spectest.web.parser.JavaAstInventoryService;
import com.spectest.web.persistence.Invariant;

public interface PropertyTemplateStrategy {

    Invariant.PropertyType supportedType();

    void validateConfig(String configJson, JavaAstInventoryService.MethodSignature method);

    String generateTestClassSource(GeneratedTestContext context);
}
