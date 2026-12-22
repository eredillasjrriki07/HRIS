package com.rdev.hris;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The dependency rules of specification section 2.4. */
class ArchitectureTests {

    private static final String IDENTITY = "com.rdev.hris.identity";
    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.rdev.hris");

    @Test
    void allModulesAreExamined() {
        for (String layer : new String[]{"contracts", "domain", "application", "infrastructure", "api"}) {
            assertTrue(CLASSES.stream().anyMatch(c -> c.getPackageName().startsWith(IDENTITY + "." + layer)), layer);
        }
    }

    @Test
    void contractsAndDomainUseOnlyJava() {
        classes().that().resideInAPackage(IDENTITY + ".contracts..")
                .should().onlyDependOnClassesThat().resideInAnyPackage("java..", IDENTITY + ".contracts..").check(CLASSES);
        classes().that().resideInAPackage(IDENTITY + ".domain..")
                .should().onlyDependOnClassesThat().resideInAnyPackage("java..", IDENTITY + ".domain..").check(CLASSES);
    }

    @Test
    void applicationUsesOnlyJavaDomainAndContracts() {
        classes().that().resideInAPackage(IDENTITY + ".application..")
                .should().onlyDependOnClassesThat().resideInAnyPackage("java..", IDENTITY + ".application..",
                        IDENTITY + ".domain..", IDENTITY + ".contracts..").check(CLASSES);
    }

    @Test
    void apiAndInfrastructureDoNotKnowEachOther() {
        noClasses().that().resideInAPackage(IDENTITY + ".api..")
                .should().dependOnClassesThat().resideInAnyPackage(IDENTITY + ".infrastructure..", "jakarta.persistence..")
                .check(CLASSES);
        noClasses().that().resideInAPackage(IDENTITY + ".infrastructure..")
                .should().dependOnClassesThat().resideInAPackage(IDENTITY + ".api..").check(CLASSES);
    }

    @Test
    void otherModulesUseOnlyTheContractsOfIdentity() {
        noClasses().that().resideOutsideOfPackage(IDENTITY + "..")
                .should().dependOnClassesThat().resideInAnyPackage(IDENTITY + ".domain..", IDENTITY + ".application..",
                        IDENTITY + ".infrastructure..", IDENTITY + ".api..").check(CLASSES);
    }
}
