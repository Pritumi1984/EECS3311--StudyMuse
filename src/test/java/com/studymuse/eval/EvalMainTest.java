package com.studymuse.eval;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.nio.file.Files;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class EvalMainTest {
    @Rule public TemporaryFolder tmp = new TemporaryFolder();

    @Test
    public void stagesBundledMaterialsUsingTheirOriginalFileNames() throws Exception {
        var materialDir = EvalMain.stageBundledMaterials(tmp.getRoot().toPath());

        Set<String> names;
        try (var files = Files.list(materialDir)) {
            names = files.map(p -> p.getFileName().toString()).collect(Collectors.toSet());
        }
        assertEquals(Set.of("design-patterns-notes.txt", "uml-notes.md"), names);
        assertTrue(Files.size(materialDir.resolve("design-patterns-notes.txt")) > 0);
        assertTrue(Files.size(materialDir.resolve("uml-notes.md")) > 0);
    }
}
