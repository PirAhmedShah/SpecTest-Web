package com.spectest.web.ai;

public record ConsentPreview(
    String externalKey,
    String requirementTitle,
    String requirementStatement,
    String targetClass,
    String methodSignature,
    String serializedPayload
) {
}
