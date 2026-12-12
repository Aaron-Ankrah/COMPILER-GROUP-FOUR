package compiler.tests;

/** Runs every suite that exists at this phase. */
public final class AllTests {
    public static void main(String[] args) {
        ScannerTests.run();
        ParserTests.run();
        SemanticTests.run();
        IrTests.run();
        CodegenVmTests.run();
        ExampleTests.run();
        System.exit(T.finish());
    }
}
