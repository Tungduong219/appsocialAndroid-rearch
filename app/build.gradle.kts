plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.google.services)
}

android {
    namespace = "com.example.appsocialver2"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.example.appsocialver2"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "2.0-rearch"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    val emulatorHostProp = (project.findProperty("emulatorHost") as String?) ?: "10.0.2.2"
    val firestorePortProp = ((project.findProperty("firestoreEmulatorPort") as String?) ?: "8080").toIntOrNull() ?: 8080

    buildTypes {
        debug {
            buildConfigField("boolean", "USE_FIREBASE_EMULATOR", "false")
            buildConfigField("String", "EMULATOR_HOST", "\"$emulatorHostProp\"")
            buildConfigField("int", "FIRESTORE_EMULATOR_PORT", "$firestorePortProp")
        }
        create("emulatorDebug") {
            initWith(getByName("debug"))
            matchingFallbacks += listOf("debug")
            buildConfigField("boolean", "USE_FIREBASE_EMULATOR", "true")
            buildConfigField("String", "EMULATOR_HOST", "\"$emulatorHostProp\"")
            buildConfigField("int", "FIRESTORE_EMULATOR_PORT", "$firestorePortProp")
        }
        release {
            isMinifyEnabled = false
            buildConfigField("boolean", "USE_FIREBASE_EMULATOR", "false")
            buildConfigField("String", "EMULATOR_HOST", "\"$emulatorHostProp\"")
            buildConfigField("int", "FIRESTORE_EMULATOR_PORT", "$firestorePortProp")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        buildConfig = true
        viewBinding = true
    }
}

androidComponents {
    beforeVariants(selector().withBuildType("emulatorDebug")) { variantBuilder ->
        (variantBuilder as? com.android.build.api.variant.HasHostTestsBuilder)
            ?.hostTests
            ?.get(com.android.build.api.variant.HostTestBuilder.UNIT_TEST_TYPE)
            ?.enable = true
    }
}

dependencies {
    implementation(project(":domain"))
    implementation(project(":device"))
    implementation(project(":data"))
    implementation(project(":presentation"))

    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.work.runtime)
    implementation(libs.room.runtime)
    implementation(libs.lifecycle.viewmodel)
    implementation(libs.camerax.view)
    implementation(libs.gson)

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.storage)
    implementation(libs.firebase.functions)

    testImplementation(libs.junit)
    testImplementation(libs.archunit.junit4)
    androidTestImplementation(libs.ext.junit)
    androidTestImplementation(libs.espresso.core)
}
