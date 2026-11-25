import org.jetbrains.kotlin.gradle.dsl.JvmTarget

/*
 * The domain model: errands, statuses, money and the words each status is
 * shown as. Plain Kotlin with no Android in it, so the rules both apps depend
 * on are checked by fast JVM unit tests.
 */
plugins {
    alias(libs.plugins.kotlin.jvm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    testImplementation(libs.junit)
}
