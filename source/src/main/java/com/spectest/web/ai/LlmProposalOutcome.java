package com.spectest.web.ai;

import com.spectest.web.persistence.Invariant;
import java.util.List;

public record LlmProposalOutcome(
    boolean usedLlm,
    boolean fallbackToManual,
    String message,
    List<Invariant> createdInvariants
) {
    public LlmProposalOutcome {
        createdInvariants = createdInvariants == null ? List.of() : List.copyOf(createdInvariants);
    }
}
