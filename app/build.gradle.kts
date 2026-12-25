import com.android.build.api.artifact.SingleArtifact
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "sh.cappyt.atrio"
    compileSdk = 36
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "sh.cappyt.atrio"
        minSdk = 33
        targetSdk = 33
        versionCode = 2
        versionName = "0.2.0-beta.1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        // The release key signs both build types, so a debug build installs over a release and keeps its data. It comes from
        // the environment on GitHub Actions and from ~/.android on the workstation. Without it, the debug key of Android.
        val folder = File(System.getProperty("user.home"), ".android")
        val local = File(folder, "atrio-release.properties")
        val keystore = System.getenv("ATRIO_KEYSTORE")?.let(::File) ?: File(folder, "atrio-release.jks")
        val password = System.getenv("ATRIO_KEYSTORE_PASSWORD")
            ?: local.takeIf { it.exists() }?.let { file -> Properties().apply { file.inputStream().use(::load) }.getProperty("storePassword") }
        if (keystore.exists() && password != null) {
            create("atrio") {
                storeFile = keystore
                storePassword = password
                keyAlias = "atrio"
                keyPassword = password
            }
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.findByName("atrio") ?: signingConfigs.getByName("debug")
        }
        release {
            isDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("atrio") ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.kotlinx.coroutines.android)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.kotlin.test.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.kxml2)
    testImplementation(libs.org.json)

    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
}

abstract class CheckNoInternetPermission : DefaultTask() {
    @get:InputFile
    abstract val manifest: RegularFileProperty

    @TaskAction
    fun check() {
        val doc = javax.xml.parsers.DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
            .newDocumentBuilder().parse(manifest.get().asFile)
        val ns = "http://schemas.android.com/apk/res/android"
        val nodes = doc.documentElement.childNodes
        val requested = (0 until nodes.length).map { nodes.item(it) }
            .filterIsInstance<org.w3c.dom.Element>()
            .filter { it.tagName.startsWith("uses-permission") }
            .map { it.getAttributeNS(ns, "name") }
        if ("android.permission.INTERNET" in requested) {
            throw GradleException("${manifest.get().asFile} requests android.permission.INTERNET")
        }
    }
}

val checkNoInternetPermission = tasks.register("checkNoInternetPermission")

androidComponents {
    onVariants { variant ->
        val perVariant = tasks.register<CheckNoInternetPermission>("check${variant.name.replaceFirstChar { it.uppercase() }}NoInternetPermission") {
            manifest.set(variant.artifacts.get(SingleArtifact.MERGED_MANIFEST))
        }
        checkNoInternetPermission.configure { dependsOn(perVariant) }
    }
}

tasks.configureEach {
    if (name == "check" || name == "assembleDebug" || name == "assembleRelease") {
        dependsOn(checkNoInternetPermission)
    }
}

// /tmp is RAM on the workstation, so each test JVM gets its temp folder under build/.
tasks.withType<Test>().configureEach {
    val testTmp = layout.buildDirectory.dir("tmp/test-jvm")
    systemProperty("java.io.tmpdir", testTmp.get().asFile.absolutePath)
    doFirst { testTmp.get().asFile.mkdirs() }
}
