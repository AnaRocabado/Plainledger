package com.plainledger.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.AccessTarget.CodeUnitAccessTarget;
import com.tngtech.archunit.core.domain.Dependency;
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
 * <p>A feature is the first package under the base package ({@code com.plainledger.ledger}). The
 * layer is the next package, if it is one of {@code controller}, {@code service}, {@code
 * repository} or {@code domain}; classes at the feature's root or in any other package still belong
 * to the feature. {@code shared} holds cross-cutting code: everyone may use it, and it is checked
 * like a feature when it uses others.
 *
 * <p>The rules are parameterized by base package so that the same rules check the production code
 * ({@code com.plainledger}) and the fixtures in {@code fixtures.architecture.*}, which prove that
 * each rule reports the violation it exists for.
 *
 * <p>Limits: the rules read bytecode, not data flow. Floating point arithmetic on local variables
 * that never touches a field, a signature, or a call or method reference taking or returning a
 * floating point value is not visible. Converting through text ({@code new
 * BigDecimal(Double.toString(d))}) is only prevented inside the domain, where no floating point is
 * allowed at all.
 */
final class ArchitectureRules {

    private static final String SHARED = "shared";
    private static final List<String> LAYERS = List.of("controller", "service", "repository", "domain");
    private static final Set<String> LAYERS_OPEN_TO_OTHER_FEATURES = Set.of("service", "domain");
    private static final Set<String> FLOATING_POINT_PRIMITIVES = Set.of("double", "float");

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

    /** ADR-0003 rule 1: controller → service → repository; only services reach repositories. */
    ArchRule layerDirection() {
        return CompositeArchRule.of(classes()
                        .that()
                        .resideInAPackage(layer("repository"))
                        .should()
                        .onlyHaveDependentClassesThat()
                        .resideInAnyPackage(layer("service"), layer("repository"))
                        .as("repositories are used only by services and other repositories")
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

    /** ADR-0003 rule 3: any class, shared code included, uses features only through their service or domain. */
    ArchRule featuresUseEachOtherThroughServicesOrDomain() {
        return classes()
                .that(belongToAFeature())
                .should(onlyUseOtherFeaturesThroughServiceOrDomain())
                .allowEmptyShould(true);
    }

    /** Closes bypasses by package naming: a controller is always in a controller package, shared too. */
    ArchRule controllersLiveInControllerPackages() {
        return classes()
                .that()
                .areMetaAnnotatedWith(Controller.class)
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

    /** Feature (or {@code shared}) and layer of a class; empty for classes outside the base package. */
    private Optional<Location> locate(JavaClass type) {
        String packageName = type.getPackageName();
        if (!packageName.startsWith(basePackage + ".")) {
            return Optional.empty();
        }
        String[] segments = packageName.substring(basePackage.length() + 1).split("\\.");
        String layer = segments.length > 1 && LAYERS.contains(segments[1]) ? segments[1] : "";
        return Optional.of(new Location(segments[0], layer));
    }

    /** Where a dependency may not go: another feature's packages other than service and domain. */
    private Optional<Location> locateFeatureTarget(JavaClass type) {
        return locate(type).filter(location -> !location.feature().equals(SHARED));
    }

    private record Location(String feature, String layer) {}

    private DescribedPredicate<JavaClass> belongToAFeature() {
        return DescribedPredicate.describe(
                "belong to a feature or to shared code", type -> locate(type).isPresent());
    }

    private ArchCondition<JavaClass> onlyUseOtherFeaturesThroughServiceOrDomain() {
        return new ArchCondition<>("only use other features through their service or domain packages") {
            @Override
            public void check(JavaClass origin, ConditionEvents events) {
                Location from = locate(origin).orElseThrow();
                for (Dependency dependency : origin.getDirectDependenciesFromSelf()) {
                    locateFeatureTarget(dependency.getTargetClass().getBaseComponentType())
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
                "not use floating point types, nor call or reference methods that take or return them") {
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
                for (JavaCodeUnitAccess<?> access : type.getCodeUnitAccessesFromSelf()) {
                    CodeUnitAccessTarget target = access.getTarget();
                    if (isFloatingPoint(target.getRawReturnType())
                            || target.getRawParameterTypes().stream().anyMatch(ArchitectureRules::isFloatingPoint)) {
                        events.add(SimpleConditionEvent.violated(
                                access, access.getDescription() + " takes or returns a floating point value"));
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

    /** {@code double}, {@code float}, and JDK types built on them: Double, OptionalDouble, DoubleStream... */
    private static boolean isFloatingPoint(JavaClass type) {
        JavaClass base = type.getBaseComponentType();
        String simpleName = base.getSimpleName();
        return FLOATING_POINT_PRIMITIVES.contains(base.getName())
                || (base.getName().startsWith("java.")
                        && (simpleName.contains("Double") || simpleName.contains("Float")));
    }
}
