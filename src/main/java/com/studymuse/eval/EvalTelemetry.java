package com.studymuse.eval;

import com.studymuse.llm.LLMResponse;
import com.studymuse.llm.Prompt;
import com.studymuse.tools.ToolResult;
import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.context.Scope;
import org.json.JSONObject;
import org.json.JSONArray;

import java.util.Map;
import java.util.concurrent.Callable;

/** Scoped evaluation instrumentation; no-op during normal application use. */
public final class EvalTelemetry {
    private static volatile boolean evaluationMode;
    private static final ThreadLocal<EvalTrace> CURRENT = new ThreadLocal<>();
    private static final ThreadLocal<Long> DEADLINE = new ThreadLocal<>();
    private EvalTelemetry() {}

    public static void enableEvaluationMode() { evaluationMode = true; }
    public static boolean isActive() { return evaluationMode; }
    public static AutoCloseable inputDeadline() {
        Long previous = DEADLINE.get(); DEADLINE.set(System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(90));
        return () -> { if (previous == null) DEADLINE.remove(); else DEADLINE.set(previous); };
    }
    public static int requestTimeoutSeconds() {
        Long deadline = DEADLINE.get();
        if (deadline == null) return 30;
        long remaining = java.util.concurrent.TimeUnit.NANOSECONDS.toSeconds(deadline - System.nanoTime());
        if (remaining <= 0) throw new com.studymuse.llm.LLMException("Evaluation input time limit reached.", false);
        return (int) Math.max(1, Math.min(30, remaining));
    }
    public static AutoCloseable use(EvalTrace trace) {
        EvalTrace previous = CURRENT.get(); CURRENT.set(trace);
        return () -> { if (previous == null) CURRENT.remove(); else CURRENT.set(previous); };
    }

    public static <T> T modelCall(String model, Prompt prompt, Callable<T> call) {
        EvalTrace trace = CURRENT.get();
        if (trace == null) return unchecked(call);
        Span span = trace.tracer().spanBuilder("chat " + model).startSpan();
        span.setAttribute("gen_ai.operation.name", "chat");
        span.setAttribute("gen_ai.request.model", model);
        JSONArray input = new JSONArray();
        if (prompt.system() != null && !prompt.system().isBlank())
            input.put(new JSONObject().put("role", "system").put("content", prompt.system()));
        prompt.messages().forEach(message -> input.put(new JSONObject().put("role", message.role()).put("content", message.text())));
        span.setAttribute("gen_ai.input.messages", input.toString());
        try (Scope ignored = span.makeCurrent()) {
            T result = call.call();
            if (result instanceof LLMResponse response) {
                span.setAttribute("gen_ai.response.model", response.model());
                span.setAttribute("gen_ai.output.messages", new JSONArray().put(
                        new JSONObject().put("role", "assistant").put("content", response.text())).toString());
            }
            span.setStatus(StatusCode.OK); return result;
        } catch (Throwable e) { span.setStatus(StatusCode.ERROR); span.recordException(e); throw wrap(e); }
        finally { span.end(); }
    }

    public static ToolResult toolCall(String name, Map<String,Object> args, Callable<ToolResult> call) {
        EvalTrace trace = CURRENT.get(); if (trace == null) return unchecked(call);
        Span span = trace.tracer().spanBuilder("execute_tool " + name).startSpan();
        span.setAttribute("gen_ai.operation.name", "execute_tool");
        span.setAttribute("gen_ai.tool.name", name);
        span.setAttribute("gen_ai.tool.call.arguments", new JSONObject(args).toString());
        try (Scope ignored = span.makeCurrent()) {
            ToolResult r = call.call();
            span.setAttribute("gen_ai.tool.call.result", r.success()
                    ? new JSONObject().put("result", r.data()).toString()
                    : new JSONObject().put("error", r.error()).toString());
            span.setStatus(r.success() ? StatusCode.OK : StatusCode.ERROR); return r;
        } catch (RuntimeException e) {
            span.setAttribute("gen_ai.tool.call.result", new JSONObject().put("error", e.getMessage()).toString());
            span.setStatus(StatusCode.ERROR); span.recordException(e);
            return ToolResult.fail(e.getMessage());
        } catch (Throwable e) { span.setStatus(StatusCode.ERROR); span.recordException(e); throw wrap(e); }
        finally { span.end(); }
    }

    private static <T> T unchecked(Callable<T> c) { try { return c.call(); } catch (Throwable e) { throw wrap(e); } }
    private static RuntimeException wrap(Throwable e) { return e instanceof RuntimeException r ? r : new RuntimeException(e); }
}
