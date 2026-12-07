package com.example.appsocialver2;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition;
import org.junit.Test;

/**
 * Automated Architecture Fitness Function enforcing MV1 / AD01 / AD10 rules (K2, K8).
 */
public class ArchitectureRulesTest {

    private final JavaClasses importedClasses = new ClassFileImporter().importPackages("com.appsocial");

    @Test
    public void domainMustNotDependOnAndroidOrFirebaseOrOuterLayers() {
        ArchRule rule = ArchRuleDefinition.noClasses()
                .that().resideInAPackage("com.appsocial.domain..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "android..",
                        "androidx..",
                        "com.google.firebase..",
                        "com.google.android.gms..",
                        "com.appsocial.data..",
                        "com.appsocial.device..",
                        "com.appsocial.presentation.."
                );
        rule.check(importedClasses);
    }

    @Test
    public void presentationMustNotDependOnFirebaseOrDataOrDeviceImplementations() {
        ArchRule rule = ArchRuleDefinition.noClasses()
                .that().resideInAPackage("com.appsocial.presentation..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "com.google.firebase..",
                        "com.appsocial.data..",
                        "com.appsocial.device..",
                        "android.hardware.SensorManager",
                        "android.hardware.Sensor"
                );
        rule.check(importedClasses);
    }

    @Test
    public void dataMustNotDependOnPresentationOrDevice() {
        ArchRule rule = ArchRuleDefinition.noClasses()
                .that().resideInAPackage("com.appsocial.data..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "com.appsocial.presentation..",
                        "com.appsocial.device.."
                );
        rule.check(importedClasses);
    }

    @Test
    public void deviceMustNotDependOnFirebaseOrPresentationOrData() {
        ArchRule rule = ArchRuleDefinition.noClasses()
                .that().resideInAPackage("com.appsocial.device..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "com.google.firebase..",
                        "com.appsocial.presentation..",
                        "com.appsocial.data.."
                );
        rule.check(importedClasses);
    }
}
