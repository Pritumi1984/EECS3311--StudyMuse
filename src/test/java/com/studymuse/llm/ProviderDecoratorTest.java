package com.studymuse.llm;

import com.studymuse.agent.PromptBuilder;
import org.junit.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/** Decorator / Strategy layer: retries and model fallback behave correctly without calling a real LLM. */
public class ProviderDecoratorTest {

    private final Prompt prompt = new PromptBuilder().withUserRequest("hi").build();

    /** Fails with the given errors in order, then answers "ok". */
    private static LLMProvider scripted(AtomicInteger calls, LLMException... errors) {
        return new LLMProvider() {
            public LLMResponse send(Prompt p) {
                int i = calls.getAndIncrement();
                if (i < errors.length) {
                    throw errors[i];
                }
                return new LLMResponse("ok", 1, 1, "test");
            }
            public String getName() { return "scripted"; }
        };
    }

    @Test
    public void retriesRetryableErrorsThenSucceeds() {
        AtomicInteger calls = new AtomicInteger();
        LLMProvider p = new RetryingProvider(scripted(calls, new LLMException("503", true)), 2, 0);
        assertEquals("ok", p.send(prompt).text());
        assertEquals(2, calls.get());
    }

    @Test
    public void doesNotRetryNonRetryableErrors() {
        AtomicInteger calls = new AtomicInteger();
        LLMProvider p = new RetryingProvider(scripted(calls, new LLMException("400 bad key", false)), 2, 0);
        try {
            p.send(prompt);
            fail("expected LLMException");
        } catch (LLMException e) {
            assertEquals(1, calls.get());
        }
    }

    @Test
    public void givesUpAfterMaxRetries() {
        AtomicInteger calls = new AtomicInteger();
        LLMException busy = new LLMException("503", true);
        LLMProvider p = new RetryingProvider(scripted(calls, busy, busy, busy, busy), 2, 0);
        try {
            p.send(prompt);
            fail("expected LLMException");
        } catch (LLMException e) {
            assertEquals(3, calls.get());
        }
    }

    @Test
    public void fallbackMovesOnForBusyOrMissingModels() {
        AtomicInteger a = new AtomicInteger();
        AtomicInteger b = new AtomicInteger();
        AtomicInteger c = new AtomicInteger();
        LLMProvider chain = new FallbackProvider(List.of(
                scripted(a, new LLMException("Gemini error 503: high demand", true)),
                scripted(b, new LLMException("Gemini error 404: model not found", false)),
                scripted(c)));
        assertEquals("ok", chain.send(prompt).text());
        assertEquals(1, c.get());
    }

    @Test
    public void fallbackStopsOnOtherErrors() {
        AtomicInteger a = new AtomicInteger();
        AtomicInteger b = new AtomicInteger();
        LLMProvider chain = new FallbackProvider(List.of(
                scripted(a, new LLMException("Gemini error 400: API key not valid", false)), scripted(b)));
        try {
            chain.send(prompt);
            fail("expected LLMException");
        } catch (LLMException e) {
            assertTrue(e.getMessage().contains("API key"));
            assertEquals(0, b.get());
        }
    }

    @Test(expected = IllegalArgumentException.class)
    public void fallbackNeedsAtLeastOneProvider() {
        new FallbackProvider(List.of());
    }
}
