package com.studymuse.eval;

import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.sdk.OpenTelemetrySdk;
import io.opentelemetry.exporter.otlp.http.trace.OtlpHttpSpanExporter;
import io.opentelemetry.sdk.common.CompletableResultCode;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.data.SpanData;
import io.opentelemetry.sdk.trace.export.SimpleSpanProcessor;
import io.opentelemetry.sdk.trace.export.SpanExporter;
import org.json.JSONObject;
import java.time.Duration;
import java.util.Collection;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.TimeUnit;

/** One OTLP exporter per KUMA input. */
final class EvalTrace implements AutoCloseable {
    private final CheckedExporter exporter;
    private final SdkTracerProvider provider;
    private EvalTrace(CheckedExporter exporter) {
        this.exporter = exporter;
        this.provider = SdkTracerProvider.builder().addSpanProcessor(SimpleSpanProcessor.create(exporter)).build();
        OpenTelemetrySdk.builder().setTracerProvider(provider).build();
    }
    static EvalTrace fromSettings(JSONObject settings) {
        String endpoint = settings.getString("OTEL_EXPORTER_OTLP_TRACES_ENDPOINT");
        String protocol = settings.getString("OTEL_EXPORTER_OTLP_TRACES_PROTOCOL");
        String headers = settings.getString("OTEL_EXPORTER_OTLP_TRACES_HEADERS");
        String prefix = "Authorization=";
        if (!protocol.equals("http/protobuf") || !headers.startsWith(prefix + "Bearer "))
            throw new IllegalStateException("Invalid OTLP settings from KUMA runner");
        SpanExporter delegate = OtlpHttpSpanExporter.builder().setEndpoint(endpoint)
                .addHeader("Authorization", headers.substring(prefix.length())).setTimeout(Duration.ofSeconds(3)).build();
        return new EvalTrace(new CheckedExporter(delegate));
    }
    Tracer tracer() { return provider.get("studymuse.kuma.eval"); }
    void requireDelivered() {
        boolean flushed = provider.forceFlush().join(4, TimeUnit.SECONDS).isSuccess();
        boolean delivered = !exporter.exports.isEmpty() && CompletableResultCode.ofAll(exporter.exports).join(4, TimeUnit.SECONDS).isSuccess();
        if (!flushed || !delivered) throw new IllegalStateException("Trace export failed");
    }
    public void close() { provider.close(); }
    private static final class CheckedExporter implements SpanExporter {
        private final SpanExporter delegate; private final Collection<CompletableResultCode> exports = new ConcurrentLinkedQueue<>();
        CheckedExporter(SpanExporter delegate) { this.delegate = delegate; }
        public CompletableResultCode export(Collection<SpanData> spans) { var result = delegate.export(spans); exports.add(result); return result; }
        public CompletableResultCode flush() { return delegate.flush(); }
        public CompletableResultCode shutdown() { return delegate.shutdown(); }
    }
}
