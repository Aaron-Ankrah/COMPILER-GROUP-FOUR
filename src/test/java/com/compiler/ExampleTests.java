package compiler.tests;

import compiler.util.CompilationFailed;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static compiler.tests.T.*;

/**
 * End-to-end tests over the files in examples/.
 *  - examples/NAME.mini must print exactly examples/expected/NAME.out, with and without -O
 *  - examples/errors/*.mini must fail to compile
 */
public final class ExampleTests {
    public static void run() {
        suite("End-to-end: examples/");
        Path dir = Path.of("examples");
        if (!Files.isDirectory(dir)) {
            test("examples directory exists (run tests from the project root)", () -> isTrue(false, "examples/ not found"));
            return;
        }
        for (Path p : list(dir, ".mini")) {
            String name = p.getFileName().toString().replace(".mini", "");
            Path expected = dir.resolve("expected").resolve(name + ".out");
            test(name + ".mini  (plain)", () -> eq(read(expected), Driver0.out(read(p))));
            test(name + ".mini  (-O)", () -> eq(read(expected), Driver0.outOpt(read(p))));
        }
        for (Path p : list(dir.resolve("errors"), ".mini")) {
            test("errors/" + p.getFileName() + " is rejected", () -> {
                try {
                    Driver0.out(read(p));
                } catch (CompilationFailed e) {
                    isTrue(!e.diagnostics().isEmpty(), "no diagnostics");
                    return;
                }
                throw new AssertionError("expected a compile error");
            });
        }
    }

    private static List<Path> list(Path d, String ext) {
        try (Stream<Path> s = Files.list(d)) {
            return s.filter(f -> f.toString().endsWith(ext)).sorted().collect(Collectors.toList());
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private static String read(Path p) {
        try {
            return Files.readString(p, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    public static void main(String[] args) {
        run();
        System.exit(finish());
    }
}
