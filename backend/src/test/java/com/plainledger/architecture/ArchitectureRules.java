package com.plainledger.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.AccessTarget.CodeUnitAccessTarget;
import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaCall;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaCodeUnit;
import com.tngtech.archunit.core.domain.JavaCodeUnitAccess;
import com.tngtech.archunit.core.domain.JavaConstructor;
import com.tngtech.archunit.core.domain.JavaField;
import com.tngtech.archunit.core.domain.JavaType;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.CompositeArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.repository.Repository;
import org.springframework.stereotype.Controller;

/**
 * Package and arithmetic rules from ADR-0003 and ADR-0006, for one base package.
 *
 * <p>A feature is the first package under the base package ({@code com.plainledger.ledger}),
 * except {@code shared}, which holds cross-cutting code. The layer is the next package, if it is
 * one of {@code controller}, {@code service}, {@code repository} or {@code domain}; classes at the
 * feature's root or in any other package still belong to the feature.
 *
 * <p>The rules are parameterized by base package so that the same rules check the production code
 * ({@code com.plainledger}) and the fixtures in {@code fixtures.architecture.*}, which prove that
 * each rule reports the violation it exists for.
 *
 * <p>Limit: the rules read bytecode, so floating point arithmetic on local variables that never
 * touches a field, a signature or a method returning a floating point value is not visible.
 */
final class ArchitectureRules {

    private static final String SHARED = "shared";
    private static final List<String> LAYERS = List.of("controller", "service", "repository", "domain");
    private static final Set<String> LAYERS_OPEN_TO_OTHER_FEATURES = Set.of("service", "domain");
    private static final Set<String> FLOATING_POINT_TYPES =
            Set.of("double", "float", Double.class.getName(), Float.class.getName());

    private final String basePackage;

    private ArchitectureRules(String basePackage) {
        this.basePackage = basePackage;
    }

    static ArchitectureRules forBasePackage(String basePackage) {
        return new ArchitectureRules(basePackage);
    }

    List<ArchRule> all() {
        return List.of(
                layerDirection(),
                domainIsFrameworkFree(),
                featuresUseEachOtherThroughServicesOrDomain(),
                controllersLiveInControllerPackages(),
                springDataRepositoriesLiveInRepositoryPackages(),
                domainHasNoFloatingPoint(),
                noBigDecimalFromDouble());
    }

    /** ADR-0003 rule 1: controller → service → repository, never upwards or skipping the service. */
    ArchRule layerDirection() {
        return CompositeArchRule.of(noClasses()
                        .that()
                        .resideInAPackage(layer("controller"))
                        .should()
                        .dependOnClassesThat()
                        .resideInAPackage(layer("repository"))
                        .as("controllers do not use repositories")
                        .allowEmptyShould(true))
                .and(noClasses()
                        .that()
                        .resideInAPackage(layer("service"))
                        .should()
                        .dependOnClassesThat()
                        .resideInAPackage(layer("controller"))
                        .as("services do not use controllers")
                        .allowEmptyShould(true))
                .and(noClasses()
                        .that()
                        .resideInAPackage(layer("repository"))
                        .should()
                        .dependOnClassesThat()
                        .resideInAnyPackage(layer("service"), layer("controller"))
                        .as("repositories do not use services or controllers")
                        .allowEmptyShould(true));
    }

    /** ADR-0003 rule 2: the domain is plain Java. */
    ArchRule domainIsFrameworkFree() {
        return noClasses()
                .that()
                .resideInAPackage(layer("domain"))
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(
                        "org.springframework..",
                        "jakarta..",
                        layer("controller"),
                        layer("service"),
                        layer("repository"))
                .as("domain classes do not depend on frameworks or on other layers")
                .allowEmptyShould(true);
    }

    /** ADR-0003 rule 3: any class of a feature uses other features only through their service or domain. */
    ArchRule featuresUseEachOtherThroughServicesOrDomain() {
        return classes()
                .that(belongToAFeature())
                .should(onlyUseOtherFeaturesThroughServiceOrDomain())
                .allowEmptyShould(true);
    }

    /** Closes the bypass of rule 1 by package naming: a controller is always in a controller package. */
    ArchRule controllersLiveInControllerPackages() {
        return classes()
                .that()
                .areMetaAnnotatedWith(Controller.class)
                .and()
                .resideOutsideOfPackage(basePackage + "." + SHARED + "..")
                .should()
                .resideInAPackage(layer("controller"))
                .as("Spring MVC controllers live in a controller package")
                .allowEmptyShould(true);
    }

    /** Same for persistence: a Spring Data repository is always in a repository package. */
    ArchRule springDataRepositoriesLiveInRepositoryPackages() {
        return classes()
                .that()
                .areAssignableTo(Repository.class)
                .should()
                .resideInAPackage(layer("repository"))
                .as("Spring Data repositories live in a repository package")
                .allowEmptyShould(true);
    }

    /** ADR-0006: no binary floating point in the domain. */
    ArchRule domainHasNoFloatingPoint() {
        return classes()
                .that()
                .resideInAPackage(layer("domain"))
                .should(notUseFloatingPoint())
                .allowEmptyShould(true);
    }

    /** ADR-0006: a BigDecimal built from a double already carries the binary rounding error. */
    ArchRule noBigDecimalFromDouble() {
        return classes().should(notBuildBigDecimalFromDouble()).allowEmptyShould(true);
    }

    private String layer(String name) {
        return basePackage + ".*." + name + "..";
    }

    /** Feature and layer of a class; empty for classes outside the base package or in {@code shared}. */
    private Optional<Location> locate(JavaClass type) {
        String packageName = type.getPackageName();
        if (!packageName.startsWith(basePackage + ".")) {
            return Optional.empty();
        }
        String[] segments = packageName.substring(basePackage.length() + 1).split("\\.");
        if (segments[0].equals(SHARED)) {
            return Optional.empty();
        }
        String layer = segments.length > 1 && LAYERS.contains(segments[1]) ? segments[1] : "";
        return Optional.of(new Location(segments[0], layer));
    }

    private record Location(String feature, String layer) {}

    private DescribedPredicate<JavaClass> belongToAFeature() {
        return DescribedPredicate.describe(
                "belong to a feature", type -> locate(type).isPresent());
    }

    private ArchCondition<JavaClass> onlyUseOtherFeaturesThroughServiceOrDomain() {
        return new ArchCondition<>("only use other features through their service or domain packages") {
            @Override
            public void check(JavaClass origin, ConditionEvents events) {
                Location from = locate(origin).orElseThrow();
                for (Dependency dependency : origin.getDirectDependenciesFromSelf()) {
                    locate(dependency.getTargetClass().getBaseComponentType())
                            .filter(to -> !to.feature().equals(from.feature()))
                            .filter(to -> !LAYERS_OPEN_TO_OTHER_FEATURES.contains(to.layer()))
                            .ifPresent(to -> events.add(SimpleConditionEvent.violated(
                                    dependency,
                                    dependency.getDescription() + " uses feature '" + to.feature()
                                            + "' outside its service and domain packages")));
                }
            }
        };
    }

    private static ArchCondition<JavaClass> notUseFloatingPoint() {
        return new ArchCondition<>(
                "not use double or float, boxed or as a type argument, nor call methods returning them") {
            @Override
            public void check(JavaClass type, ConditionEvents events) {
                for (JavaField field : type.getFields()) {
                    if (involvesFloatingPoint(List.of(field.getType()))) {
                        events.add(SimpleConditionEvent.violated(
                                field, field.getFullName() + " has a floating point type"));
                    }
                }
                for (JavaCodeUnit codeUnit : type.getCodeUnits()) {
                    if (involvesFloatingPoint(codeUnit.getParameterTypes())
                            || involvesFloatingPoint(List.of(codeUnit.getReturnType()))) {
                        events.add(SimpleConditionEvent.violated(
                                codeUnit, codeUnit.getFullName() + " has a floating point parameter or return type"));
                    }
                }
                for (JavaCall<?> call : type.getCodeUnitCallsFromSelf()) {
                    if (isFloatingPoint(call.getTarget().getRawReturnType())) {
                        events.add(SimpleConditionEvent.violated(
                                call, call.getDescription() + " returns a floating point value"));
                    }
                }
            }
        };
    }

    private static ArchCondition<JavaClass> notBuildBigDecimalFromDouble() {
        return new ArchCondition<>("not build a BigDecimal from a double, by a call or a method reference") {
            @Override
            public void check(JavaClass type, ConditionEvents events) {
                for (JavaCodeUnitAccess<?> access : type.getCodeUnitAccessesFromSelf()) {
                    if (buildsBigDecimalFromDouble(access.getTarget())) {
                        events.add(SimpleConditionEvent.violated(access, access.getDescription()));
                    }
                }
            }
        };
    }

    private static boolean buildsBigDecimalFromDouble(CodeUnitAccessTarget target) {
        if (!target.getOwner().isEquivalentTo(BigDecimal.class)) {
            return false;
        }
        List<String> parameters =
                target.getRawParameterTypes().stream().map(JavaClass::getName).toList();
        boolean constructorFromDouble = target.getName().equals(JavaConstructor.CONSTRUCTOR_NAME)
                && !parameters.isEmpty()
                && parameters.getFirst().equals("double");
        boolean valueOfDouble = target.getName().equals("valueOf") && parameters.equals(List.of("double"));
        return constructorFromDouble || valueOfDouble;
    }

    private static boolean involvesFloatingPoint(Collection<? extends JavaType> types) {
        return types.stream()
                .flatMap(type -> type.getAllInvolvedRawTypes().stream())
                .anyMatch(ArchitectureRules::isFloatingPoint);
    }

    private static boolean isFloatingPoint(JavaClass type) {
        return FLOATING_POINT_TYPES.contains(type.getBaseComponentType().getName());
    }
}
