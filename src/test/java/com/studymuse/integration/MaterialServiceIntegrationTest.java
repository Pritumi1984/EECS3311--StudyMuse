package com.studymuse.integration;

import com.studymuse.documents.DocumentReaderFactory;
import com.studymuse.documents.SearchIndex;
import com.studymuse.documents.TextChunker;
import com.studymuse.documents.UnsupportedFileException;
import com.studymuse.domain.Course;
import com.studymuse.domain.Material;
import com.studymuse.persistence.JsonCourseRepository;
import com.studymuse.services.DuplicateMaterialException;
import com.studymuse.services.MaterialService;
import com.studymuse.services.StudyException;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** F01 integration: reader factory + chunker + search index + JSON repository working together. */
public class MaterialServiceIntegrationTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private MaterialService service;
    private SearchIndex index;
    private JsonCourseRepository repository;
    private Path dataDir;

    @Before
    public void setUp() throws Exception {
        dataDir = tmp.newFolder("data").toPath();
        index = new SearchIndex();
        repository = new JsonCourseRepository(dataDir);
        service = new MaterialService(new DocumentReaderFactory(), new TextChunker(), index, repository);
    }

    private Path file(String name, String text) throws Exception {
        Path p = tmp.getRoot().toPath().resolve(name);
        Files.writeString(p, text);
        return p;
    }

    @Test
    public void uploadIndexesAndPersistsTheMaterial() throws Exception {
        Course c = service.createCourse("EECS3311");
        Material m = service.upload(c.getId(), file("uml.md", "A sequence diagram shows messages over time."), false);
        assertEquals(1, m.getChunks().size());
        assertEquals("uml.md", index.search(c.getId(), "sequence diagram", 5).get(0).getSourceName());

        // a fresh repository reads the same data from disk
        Course reloaded = new JsonCourseRepository(dataDir).findCourse(c.getId()).orElseThrow();
        assertEquals(1, reloaded.getMaterials().size());
        assertEquals("uml.md", reloaded.getMaterials().get(0).getFileName());
    }

    @Test(expected = DuplicateMaterialException.class)
    public void duplicateUploadIsRejectedWithoutReplace() throws Exception {
        Course c = service.createCourse("EECS3311");
        Path f = file("notes.txt", "observer pattern");
        service.upload(c.getId(), f, false);
        service.upload(c.getId(), f, false);
    }

    @Test
    public void replaceKeepsOneMaterialAndReindexes() throws Exception {
        Course c = service.createCourse("EECS3311");
        Path f = file("notes.txt", "observer pattern");
        Material first = service.upload(c.getId(), f, false);
        Files.writeString(f, "decorator pattern");
        Material second = service.upload(c.getId(), f, true);
        assertEquals(first.getId(), second.getId());
        assertEquals(1, service.getCourse(c.getId()).getMaterials().size());
        assertTrue(index.search(c.getId(), "observer", 5).isEmpty());
        assertFalse(index.search(c.getId(), "decorator", 5).isEmpty());
    }

    @Test(expected = UnsupportedFileException.class)
    public void unsupportedExtensionIsRejected() throws Exception {
        Course c = service.createCourse("EECS3311");
        service.upload(c.getId(), file("slides.pptx", "x"), false);
    }

    @Test(expected = StudyException.class)
    public void missingFileIsRejected() {
        Course c = service.createCourse("EECS3311");
        service.upload(c.getId(), tmp.getRoot().toPath().resolve("nope.txt"), false);
    }

    @Test(expected = StudyException.class)
    public void unknownCourseIsRejected() {
        service.getCourse("no-such-course");
    }

    @Test
    public void rebuildIndexRestoresSearchAfterRestart() throws Exception {
        Course c = service.createCourse("EECS3311");
        service.upload(c.getId(), file("dp.txt", "the facade pattern simplifies a subsystem"), false);
        SearchIndex freshIndex = new SearchIndex();
        new MaterialService(new DocumentReaderFactory(), new TextChunker(), freshIndex, new JsonCourseRepository(dataDir))
                .rebuildIndex();
        assertFalse(freshIndex.search(c.getId(), "facade", 5).isEmpty());
    }
}
