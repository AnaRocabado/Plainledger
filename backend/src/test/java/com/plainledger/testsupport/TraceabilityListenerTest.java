package com.plainledger.testsupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.platform.launcher.Launcher;
import org.junit.platform.launcher.core.LauncherConfig;
import org.junit.platform.launcher.core.LauncherDiscoveryRequestBuilder;
import org.junit.platform.launcher.core.LauncherFactory;

@Verifies("FOUND-AC-09")
class TraceabilityListenerTest {

    @TempDir
    Path outputDir;

    @Test
    void recordsAnnotatedTestsWithTheirStatusAndCriteria() throws IOException {
        run(new TraceabilityListener(Optional.of("sample"), outputDir));

        String evidence = Files.readString(outputDir.resolve("sample.json"));
        assertThat(evidence)
                .contains("\"format\": \"plainledger-evidence/v1\"")
                .contains("\"suite\": \"sample\"")
                .contains("SampleTests#passes\", \"name\": \"passes()\", \"status\": \"passed\", "
                        + "\"criteria\": [\"SAMPLE-AC-01\", \"SAMPLE-AC-09\"]")
                .contains("SampleTests#fails\", \"name\": \"fails()\", \"status\": \"failed\", "
                        + "\"criteria\": [\"SAMPLE-AC-02\", \"SAMPLE-AC-09\"]")
                .contains("SampleTests#disabled\", \"name\": \"disabled()\", \"status\": \"skipped\"")
                .contains("SampleTests#inheritsClassCriteria\", \"name\": \"inheritsClassCriteria()\", "
                        + "\"status\": \"passed\", \"criteria\": [\"SAMPLE-AC-09\"]")
                .contains("SampleTests$Inner#inheritsFromEnclosingClass\", \"name\": \"inheritsFromEnclosingClass()\", "
                        + "\"status\": \"passed\", \"criteria\": [\"SAMPLE-AC-09\"]")
                // SampleTests is a static nested class, not @Nested: it must not inherit this class's criteria.
                .doesNotContain("FOUND-AC-09");
    }

    @Test
    void recordsAFailedAssumptionAsSkippedNotAsEvidence() throws IOException {
        run(new TraceabilityListener(Optional.of("sample"), outputDir));

        assertThat(Files.readString(outputDir.resolve("sample.json")))
                .contains("SampleTests#aborted\", \"name\": \"aborted()\", \"status\": \"skipped\", "
                        + "\"criteria\": [\"SAMPLE-AC-05\", \"SAMPLE-AC-09\"]");
    }

    /**
     * When a class fails before its tests run (here in {@code @BeforeAll}, in real life for example a
     * container that cannot start), JUnit reports only the class. Its tests must still count as failed
     * for their ACs, or another passing test of the same AC would hide the failure.
     */
    @Test
    void recordsTheTestsOfAFailedClassAsFailed() throws IOException {
        run(new TraceabilityListener(Optional.of("sample"), outputDir));

        assertThat(Files.readString(outputDir.resolve("sample.json")))
                .contains("BrokenSetupTests#neverRuns\", \"name\": \"neverRuns()\", \"status\": \"failed\", "
                        + "\"criteria\": [\"SAMPLE-AC-04\", \"SAMPLE-AC-08\"]")
                .contains("BrokenSetupTests#inheritsClassCriteria\", \"name\": \"inheritsClassCriteria()\", "
                        + "\"status\": \"failed\", \"criteria\": [\"SAMPLE-AC-08\"]")
                // A parameterized test has no invocations when its class fails: the template itself counts.
                .contains("BrokenSetupTests#parameterized\", \"name\": \"parameterized(int)\", \"status\": \"failed\", "
                        + "\"criteria\": [\"SAMPLE-AC-06\", \"SAMPLE-AC-08\"]");
    }

    @Test
    void recordsAParameterizedTestWhoseSourceFailsAsFailed() throws IOException {
        run(new TraceabilityListener(Optional.of("sample"), outputDir));

        assertThat(Files.readString(outputDir.resolve("sample.json")))
                .contains("BrokenSourceTests#fromBrokenSource\", \"name\": \"fromBrokenSource(int)\", "
                        + "\"status\": \"failed\", \"criteria\": [\"SAMPLE-AC-07\"]");
    }

    /** The gate fails on any failed test, so failures are recorded even without an AC. */
    @Test
    void recordsFailedTestsWithoutCriteria() throws IOException {
        run(new TraceabilityListener(Optional.of("sample"), outputDir));

        String evidence = Files.readString(outputDir.resolve("sample.json"));
        assertThat(evidence)
                .contains("SampleTests$Unannotated#failsWithoutCriteria\", \"name\": \"failsWithoutCriteria()\", "
                        + "\"status\": \"failed\", \"criteria\": []")
                .doesNotContain("passesWithoutCriteria");
    }

    @Test
    void writesNothingWithoutASuiteName() throws IOException {
        run(new TraceabilityListener(Optional.empty(), outputDir));

        try (var files = Files.list(outputDir)) {
            assertThat(files).isEmpty();
        }
    }

    @Test
    void escapesJsonStrings() {
        assertThat(TraceabilityListener.quote("a \"b\" \\ c\n")).isEqualTo("\"a \\\"b\\\" \\\\ c\\n\"");
    }

    private static void run(TraceabilityListener listener) {
        // Auto-registration is disabled so the real (Surefire-configured) listener does not observe
        // this nested run.
        Launcher launcher = LauncherFactory.create(LauncherConfig.builder()
                .enableTestExecutionListenerAutoRegistration(false)
                .build());
        launcher.execute(
                LauncherDiscoveryRequestBuilder.request()
                        .selectors(
                                selectClass(SampleTests.class),
                                selectClass(SampleTests.Unannotated.class),
                                selectClass(BrokenSetupTests.class),
                                selectClass(BrokenSourceTests.class))
                        .build(),
                listener);
    }

    /** Executed only by the nested launcher above; Surefire skips nested classes. */
    @Verifies("SAMPLE-AC-09")
    static class SampleTests {

        @Test
        @Verifies("SAMPLE-AC-01")
        void passes() {}

        @Test
        @Verifies("SAMPLE-AC-02")
        void fails() {
            throw new AssertionError("expected failure");
        }

        @Test
        @Disabled("expected skip")
        @Verifies("SAMPLE-AC-03")
        void disabled() {}

        @Test
        void inheritsClassCriteria() {}

        @Test
        @Verifies("SAMPLE-AC-05")
        void aborted() {
            assumeTrue(false, "expected abort");
        }

        @Nested
        class Inner {
            @Test
            void inheritsFromEnclosingClass() {}
        }

        /** Static, so it does not inherit SAMPLE-AC-09: its tests have no criteria at all. */
        static class Unannotated {

            @Test
            void failsWithoutCriteria() {
                throw new AssertionError("expected failure");
            }

            @Test
            void passesWithoutCriteria() {}
        }
    }

    /** Executed only by the nested launcher above. */
    @Verifies("SAMPLE-AC-08")
    static class BrokenSetupTests {

        @BeforeAll
        static void setUp() {
            throw new IllegalStateException("expected setup failure");
        }

        @Test
        @Verifies("SAMPLE-AC-04")
        void neverRuns() {}

        @Test
        void inheritsClassCriteria() {}

        @ParameterizedTest
        @ValueSource(ints = {1, 2})
        @Verifies("SAMPLE-AC-06")
        void parameterized(int value) {}
    }

    /** Executed only by the nested launcher above. */
    static class BrokenSourceTests {

        static Stream<Integer> values() {
            throw new IllegalStateException("expected source failure");
        }

        @ParameterizedTest
        @MethodSource("values")
        @Verifies("SAMPLE-AC-07")
        void fromBrokenSource(int value) {}
    }
}
