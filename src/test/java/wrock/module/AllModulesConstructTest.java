package wrock.module;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import java.util.HashSet;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Builds every registered module the way ModuleManager does at startup, so a bad
 * constructor (e.g. a duplicate setting name) fails here instead of crashing the game.
 * Constructors only declare settings (a few read the bootstrapped registries); none touch the
 * running game.
 */
class AllModulesConstructTest {
    @BeforeAll
    static void bootstrap() {
        // Some constructors precompute block sets from the registries (Xray).
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }

    @TestFactory
    Stream<DynamicTest> everyModuleConstructs() {
        return Modules.ALL.stream().map(c -> DynamicTest.dynamicTest(c.getSimpleName(), () -> {
            Module m = c.getDeclaredConstructor().newInstance();
            Set<String> names = new HashSet<>();
            m.settings().forEach(s -> assertTrue(names.add(s.name().toLowerCase()), "duplicate setting " + s.name()));
        }));
    }

    @TestFactory
    Stream<DynamicTest> moduleNamesAreUnique() {
        Set<String> seen = new HashSet<>();
        return Stream.of(DynamicTest.dynamicTest("unique", () -> {
            for (Class<? extends Module> c : Modules.ALL) {
                Module.Info info = c.getAnnotation(Module.Info.class);
                assertTrue(seen.add(info.name().toLowerCase()), "duplicate module " + info.name());
            }
            assertEquals(Modules.ALL.size(), seen.size());
        }));
    }
}
