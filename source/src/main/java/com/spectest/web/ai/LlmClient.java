package com.spectest.web.ai;

import com.spectest.web.persistence.Requirement;
import java.util.List;

public interface LlmClient {

    boolean isConfigured();

    ConsentPreview buildConsentPreview(Requirement requirement, String methodSignature);

    List<LlmProposal> proposeInvariants(ConsentPreview preview);
}
