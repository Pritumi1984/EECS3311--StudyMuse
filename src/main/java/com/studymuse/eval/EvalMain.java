package com.studymuse.eval;

import com.studymuse.Main;
import com.studymuse.controller.StudyAgentController;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Persistent JSON-lines session entry point used by KUMA. */
public final class EvalMain {
    private EvalMain() {}
    public static void main(String[] args) {
        Path dataDir = null;
        try {
            EvalTelemetry.enableEvaluationMode();
            dataDir = Files.createTempDirectory("studymuse-kuma-");
            StudyAgentController controller = Main.buildEvalController(dataDir);
            controller.createCourse("EECS3311");
            Path materialDir = stageBundledMaterials(dataDir);
            controller.uploadMaterial("eecs3311", materialDir.resolve("design-patterns-notes.txt"), false);
            controller.uploadMaterial("eecs3311", materialDir.resolve("uml-notes.md"), false);
            try (BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
                 PrintWriter out = new PrintWriter(System.out, true, StandardCharsets.UTF_8)) {
                String line;
                while ((line = in.readLine()) != null) process(line, controller, out);
            }
        } catch (Throwable error) {
            System.err.println("StudyMuse evaluation session failed: " + error.getMessage());
            System.exit(1);
        } finally {
            if (dataDir != null) try (var walk = Files.walk(dataDir)) {
                walk.sorted(java.util.Comparator.reverseOrder()).forEach(p -> { try { Files.deleteIfExists(p); } catch (Exception ignored) {} });
            } catch (Exception ignored) {}
        }
    }

    static Path stageBundledMaterials(Path dataDir) throws Exception {
        Path materialDir = Files.createDirectories(dataDir.resolve("materials"));
        for (String fileName : new String[]{"design-patterns-notes.txt", "uml-notes.md"}) {
            Path target = materialDir.resolve(fileName);
            try (var in = EvalMain.class.getResourceAsStream("/eval/" + fileName)) {
                if (in == null) throw new IllegalStateException("Missing packaged study resource: " + fileName);
                Files.copy(in, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        }
        return materialDir;
    }
    private static void process(String line, StudyAgentController controller, PrintWriter out) throws Exception {
        JSONObject request = new JSONObject(line);
        String id = request.getString("id");
        String answer;
        boolean exported = false;
        try (EvalTrace trace = EvalTrace.fromSettings(request.getJSONObject("otlp"));
             AutoCloseable scope = EvalTelemetry.use(trace);
             AutoCloseable deadline = EvalTelemetry.inputDeadline()) {
            answer = controller.chat("eecs3311", request.getString("input")).answer();
            try { trace.requireDelivered(); exported = true; }
            catch (RuntimeException e) { System.err.println("Trace export incomplete for input " + id); }
        }
        out.println(new JSONObject().put("id", id).put("output", answer).put("telemetry_export_ok", exported));
        if (out.checkError()) throw new IllegalStateException("Response pipe closed");
    }
}
