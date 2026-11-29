package wrock.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SafetyConfigTest {
    @TempDir Path dir;

    @Test
    void createsEmptyFileWhenMissing() throws Exception {
        SafetyConfig c = SafetyConfig.load(dir);
        assertTrue(c.whitelist().isEmpty());
        assertTrue(Files.exists(dir.resolve("safety.json")));
        assertEquals(List.of(), SafetyConfig.parse(Files.readString(dir.resolve("safety.json"))));
    }

    @Test
    void readsEntriesAndSkipsJunk() throws Exception {
        Files.writeString(dir.resolve("safety.json"),
                "{\"schemaVersion\":1,\"whitelist\":[\"a.com\", 5, null, \"b.net:25570\"],\"extra\":true}");
        assertEquals(List.of("a.com", "b.net:25570"), SafetyConfig.load(dir).whitelist());
    }

    @Test
    void malformedFailsClosedAndIsNotOverwritten() throws Exception {
        Path f = dir.resolve("safety.json");
        Files.writeString(f, "{ this is not json");
        assertTrue(SafetyConfig.load(dir).whitelist().isEmpty());
        assertEquals("{ this is not json", Files.readString(f));
    }

    @Test
    void newerSchemaRejected() {
        assertThrows(IllegalArgumentException.class, () -> SafetyConfig.parse("{\"schemaVersion\":99}"));
    }

    @Test
    void atomicWriteLeavesNoTempFiles() throws Exception {
        AtomicFiles.writeString(dir.resolve("x.json"), "1");
        AtomicFiles.writeString(dir.resolve("x.json"), "2");
        assertEquals("2", Files.readString(dir.resolve("x.json")));
        try (var s = Files.list(dir)) {
            assertEquals(1, s.count());
        }
    }
}
