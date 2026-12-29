package com.evfleet.arch;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * Chan vi pham chieu phu thuoc, thay cho {@code import-linter} cua ban Python.
 *
 * <p>Nhiem vu quan trong nhat la quy tac cuoi: {@code core.domain} va {@code core.application} khong
 * duoc biet Spring. Co the test duoc phan nghiep vu ma khong can khoi dong framework.
 */
@AnalyzeClasses(
        packages = "com.evfleet",
        importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule chieu_phu_thuoc_chi_di_vao_trong =
            layeredArchitecture()
                    .consideringOnlyDependenciesInLayers()
                    .layer("host")
                    .definedBy("com.evfleet.host..")
                    .layer("api")
                    .definedBy("com.evfleet.api..")
                    .layer("infrastructure")
                    .definedBy("com.evfleet.core.infrastructure..")
                    .layer("application")
                    .definedBy("com.evfleet.core.application..")
                    .layer("domain")
                    .definedBy("com.evfleet.core.domain..")
                    .whereLayer("host")
                    .mayNotBeAccessedByAnyLayer()
                    .whereLayer("api")
                    .mayOnlyBeAccessedByLayers("host")
                    .whereLayer("infrastructure")
                    .mayOnlyBeAccessedByLayers("host")
                    .whereLayer("application")
                    .mayOnlyBeAccessedByLayers("host", "api", "infrastructure")
                    .whereLayer("domain")
                    .mayOnlyBeAccessedByLayers("host", "api", "application", "infrastructure");

    @ArchTest
    static final ArchRule api_khong_biet_infrastructure =
            noClasses()
                    .that()
                    .resideInAPackage("com.evfleet.api..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAPackage("com.evfleet.core.infrastructure..");

    @ArchTest
    static final ArchRule infrastructure_khong_biet_api =
            noClasses()
                    .that()
                    .resideInAPackage("com.evfleet.core.infrastructure..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAPackage("com.evfleet.api..");

    @ArchTest
    static final ArchRule domain_va_application_khong_import_spring =
            noClasses()
                    .that()
                    .resideInAnyPackage("com.evfleet.core.domain..", "com.evfleet.core.application..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage(
                            "org.springframework..",
                            "jakarta..",
                            "com.zaxxer..",
                            "org.slf4j..",
                            "tools.jackson..",
                            "com.fasterxml.jackson..");
}
