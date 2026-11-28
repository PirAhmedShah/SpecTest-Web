package com.spectest.web.ai;

import com.spectest.web.persistence.Invariant;

public record LlmProposal(
    String rawPropertyType,
    Invariant.PropertyType mappedPropertyType,
    String configJson,
    String rationale,
    boolean manualOnly
) {
}
