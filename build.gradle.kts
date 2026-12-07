plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.google.services) apply false
}

// Workaround for Windows JVM @argfile parsing non-ASCII paths (e.g., "kiến trúc phần mềm") with CP_ACP
val isAsciiPath = rootDir.absolutePath.all { it.code < 128 }
if (!isAsciiPath) {
    val asciiBuildBase = File(System.getProperty("java.io.tmpdir"), "AppSocialReArch-build")
    allprojects {
        layout.buildDirectory.set(File(asciiBuildBase, project.name))
    }
}
