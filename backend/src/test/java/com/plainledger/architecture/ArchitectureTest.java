package com.plainledger.architecture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.plainledger.testsupport.Verifies;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import java.util.function.Function;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Applies {@link ArchitectureRules} to the code base, and proves with the fixtures in {@code
 * fixtures.architecture.*} that every rule reports each violation it exists for. Assertions name a
 * unique field or method of the fixture, so a rule that silently stops matching (for example after
 * a typo in a package pattern) fails a specific test.
 */
class ArchitectureTest {

    /**
     * Not evidence for an AC: while no feature exists, these rules have nothing to inspect. The
     * fixtures below are the evidence; this test keeps future production code honest.
     */
    @Test
    void productionCodeFollowsAllRules() {
        JavaClasses production = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("com.plainledger");
        ArchitectureRules.forBasePackage("com.plainledger").all().forEach(rule -> rule.check(production));
    }

    @Test
    void testCodeNeverBuildsBigDecimalFromDouble() {
        JavaClasses tests = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.ONLY_INCLUDE_TESTS)
                .importPackages("com.plainledger");
        assertThat(tests).as("imported test classes").isNotEmpty();
        ArchitectureRules.forBasePackage("com.plainledger")
                .noBigDecimalFromDouble()
                .check(tests);
    }

    @Test
    @Verifies({"FOUND-AC-03", "FOUND-AC-04"})
    void compliantCodePassesAllRules() {
        Fixture compliant = new Fixture("compliant");
        compliant
                .rules()
                .all()
                .forEach(rule -> assertThatCode(() -> rule.check(compliant.classes()))
                        .as(rule.getDescription())
                        .doesNotThrowAnyException());
    }

    @Nested
    @Verifies("FOUND-AC-03")
    class LayerDirection {

        private final Fixture layering = new Fixture("layering");

        @Test
        void controllerUsingARepository() {
            layering.assertViolation(ArchitectureRules::layerDirection, "OrderController.repository");
        }

        @Test
        void serviceUsingAController() {
            layering.assertViolation(ArchitectureRules::layerDirection, "OrderService.controller");
        }

        @Test
        void helperClassUsingARepository() {
            layering.assertViolation(ArchitectureRules::layerDirection, "OrderReader.repository");
        }

        @Test
        void repositoryUsingAService() {
            layering.assertViolation(ArchitectureRules::layerDirection, "AuditRepository.service");
        }

        @Test
        void repositoryUsingAController() {
            layering.assertViolation(ArchitectureRules::layerDirection, "ExportRepository.controller");
        }
    }

    @Nested
    @Verifies("FOUND-AC-03")
    class FeatureIsolation {

        private final Fixture isolation = new Fixture("isolation");

        @Test
        void usingAnotherFeaturesRepository() {
            isolation.assertViolation(
                    ArchitectureRules::featuresUseEachOtherThroughServicesOrDomain, "BillingService.orders");
        }

        @Test
        void usingAnotherFeaturesController() {
            isolation.assertViolation(
                    ArchitectureRules::featuresUseEachOtherThroughServicesOrDomain, "BillingService.controller");
        }

        @Test
        void classAtAFeatureRootUsingAnotherFeaturesRepository() {
            isolation.assertViolation(
                    ArchitectureRules::featuresUseEachOtherThroughServicesOrDomain, "BillingJob.repository");
        }

        @Test
        void usingAnotherFeaturesRootOrOtherPackage() {
            isolation.assertViolation(
                    ArchitectureRules::featuresUseEachOtherThroughServicesOrDomain,
                    "ReportService.settings",
                    "ReportService.job");
        }

        @Test
        void sharedCodeUsingAFeaturesRepository() {
            isolation.assertViolation(
                    ArchitectureRules::featuresUseEachOtherThroughServicesOrDomain, "StatusController.orders");
        }
    }

    @Nested
    @Verifies("FOUND-AC-03")
    class Placement {

        private final Fixture placement = new Fixture("placement");

        @Test
        void controllerOutsideAControllerPackage() {
            placement.assertViolation(
                    ArchitectureRules::controllersLiveInControllerPackages, "orders.web.OrderEndpoint");
            placement.assertNotReported(
                    ArchitectureRules::controllersLiveInControllerPackages, "orders.controller.OrderController");
        }

        @Test
        void sharedControllerOutsideAControllerPackage() {
            placement.assertViolation(
                    ArchitectureRules::controllersLiveInControllerPackages, "shared.web.SharedEndpoint");
        }

        @Test
        void springDataRepositoryOutsideARepositoryPackage() {
            placement.assertViolation(
                    ArchitectureRules::springDataRepositoriesLiveInRepositoryPackages, "orders.service.OrderStore");
        }
    }

    @Nested
    @Verifies("FOUND-AC-04")
    class DomainPurity {

        private final Fixture purity = new Fixture("purity");

        @Test
        void domainDependingOnSpring() {
            purity.assertViolation(
                    ArchitectureRules::domainIsFrameworkFree, "org.springframework.stereotype.Component");
        }

        @Test
        void domainDependingOnJakarta() {
            purity.assertViolation(ArchitectureRules::domainIsFrameworkFree, "jakarta.validation.constraints.NotNull");
        }

        @Test
        void domainDependingOnAService() {
            purity.assertViolation(ArchitectureRules::domainIsFrameworkFree, "Shipment.shipping");
        }

        @Test
        void domainDependingOnAController() {
            purity.assertViolation(ArchitectureRules::domainIsFrameworkFree, "Receipt.controller");
        }

        @Test
        void domainDependingOnARepository() {
            purity.assertViolation(ArchitectureRules::domainIsFrameworkFree, "Ledger.repository");
        }
    }

    @Nested
    @Verifies("FOUND-AC-04")
    class FloatingPointInTheDomain {

        private final Fixture floatingPoint = new Fixture("floatingpoint");

        @Test
        void doubleAndFloatFields() {
            floatingPoint.assertViolation(
                    ArchitectureRules::domainHasNoFloatingPoint, "Price.amount", "Price.discount");
        }

        @Test
        void doubleAndBoxedDoubleParameters() {
            floatingPoint.assertViolation(
                    ArchitectureRules::domainHasNoFloatingPoint,
                    "Rate.scale(double)",
                    "Rate.apply(java.math.BigDecimal, java.lang.Double)");
        }

        @Test
        void floatAndBoxedFloatReturnTypes() {
            floatingPoint.assertViolation(
                    ArchitectureRules::domainHasNoFloatingPoint, "Rate.asFloat()", "Rate.asBoxedFloat()");
        }

        @Test
        void floatingPointAsATypeArgument() {
            floatingPoint.assertViolation(ArchitectureRules::domainHasNoFloatingPoint, "Basket.weights");
        }

        @Test
        void callingAMethodThatReturnsFloatingPoint() {
            floatingPoint.assertViolation(
                    ArchitectureRules::domainHasNoFloatingPoint, "calls method <java.math.BigDecimal.doubleValue()>");
        }

        @Test
        void referencingAMethodThatReturnsFloatingPoint() {
            floatingPoint.assertViolation(
                    ArchitectureRules::domainHasNoFloatingPoint,
                    "references method <java.math.BigDecimal.doubleValue()>");
        }

        @Test
        void callingAMethodThatTakesFloatingPoint() {
            floatingPoint.assertViolation(
                    ArchitectureRules::domainHasNoFloatingPoint, "calls method <java.lang.String.valueOf(double)>");
        }

        @Test
        void jdkTypesBuiltOnDouble() {
            floatingPoint.assertViolation(
                    ArchitectureRules::domainHasNoFloatingPoint, "Statistics.summary", "Statistics.mean()");
        }
    }

    @Nested
    @Verifies("FOUND-AC-04")
    class BigDecimalFromDouble {

        private final Fixture bigDecimal = new Fixture("bigdecimal");

        @Test
        void byConstructorOrValueOfCall() {
            bigDecimal.assertViolation(
                    ArchitectureRules::noBigDecimalFromDouble,
                    "PriceParser.fromConstructor(double)",
                    "PriceParser.fromConstructorWithContext(double)",
                    "PriceParser.fromValueOf(double)");
        }

        @Test
        void byMethodOrConstructorReference() {
            bigDecimal.assertViolation(
                    ArchitectureRules::noBigDecimalFromDouble,
                    "PriceParser.fromMethodReference(",
                    "PriceParser.fromConstructorReference(double)");
        }

        @Test
        void exactConversionsAreAllowed() {
            bigDecimal.assertNotReported(ArchitectureRules::noBigDecimalFromDouble, "PriceParser.fromLong");
        }
    }

    /** One fixture package, checked with rules whose base package is that fixture. */
    private record Fixture(String name) {

        ArchitectureRules rules() {
            return ArchitectureRules.forBasePackage(basePackage());
        }

        JavaClasses classes() {
            return new ClassFileImporter().importPackages(basePackage());
        }

        void assertViolation(Function<ArchitectureRules, ArchRule> rule, String... expectedInMessage) {
            assertThatThrownBy(() -> rule.apply(rules()).check(classes()))
                    .isInstanceOf(AssertionError.class)
                    .message()
                    .contains(expectedInMessage);
        }

        void assertNotReported(Function<ArchitectureRules, ArchRule> rule, String unexpectedInMessage) {
            assertThatThrownBy(() -> rule.apply(rules()).check(classes()))
                    .message()
                    .doesNotContain(unexpectedInMessage);
        }

        private String basePackage() {
            return "fixtures.architecture." + name;
        }
    }
}
