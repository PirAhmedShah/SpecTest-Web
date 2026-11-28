package com.spectest.web.ai;

import java.io.IOException;
import java.net.URI;
import java.time.Duration;

public interface LlmHttpTransport {

    String postJson(URI endpoint, String apiKey, String requestBody, Duration timeout)
        throws IOException, InterruptedException;
}
