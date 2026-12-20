plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
}

val devicePerformanceTest = providers.gradleProperty("deviceTestBuildType").orNull == "performance"

android {
  namespace = "io.github.yeiner00.rolendario"
  compileSdk { version = release(37) { minorApiLevel = 1 } }

  // Español (values) e inglés (values-en); Android 13+ ofrece elegir el idioma de la app.
  androidResources { generateLocaleConfig = true }

  defaultConfig {
    applicationId = "io.github.yeiner00.rolendario"
    minSdk = 24
    targetSdk = 37
    versionCode = 4
    versionName = "2.1"

    testInstrumentationRunner = if (devicePerformanceTest) {
      "io.github.yeiner00.rolendario.CalendarGestureInstrumentation"
    } else {
      "androidx.test.runner.AndroidJUnitRunner"
    }
  }

  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
      signingConfig = signingConfigs.getByName("release")
    }
    create("performance") {
      initWith(getByName("release"))
      // Instalación local con la misma firma que debug, pero sin su coste de
      // depuración. No requiere ni distribuye la clave privada de producción.
      signingConfig = signingConfigs.getByName("debug")
      isDebuggable = false
      isMinifyEnabled = true
      isShrinkResources = true
      testProguardFiles("proguard-test-rules.pro")
      matchingFallbacks += listOf("release")
    }
    create("evolution") {
      initWith(getByName("performance"))
      applicationIdSuffix = ".evolucion"
      versionNameSuffix = "-evolucion"
      matchingFallbacks += listOf("release")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
    isCoreLibraryDesugaringEnabled = true
  }
  buildFeatures {
    compose = true
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
  testBuildType = providers.gradleProperty("deviceTestBuildType").getOrElse("debug")
  sourceSets {
    getByName("test").java.directories.add("src/sharedTest/java")
    getByName("androidTest").apply {
      if (devicePerformanceTest) {
        // The native runner must not package separately shrunk AndroidX/desugar
        // test dependencies that shadow classes from the optimized app.
        java.directories.clear()
        java.directories.addAll(listOf("src/androidTestPerformance/java", "src/sharedTest/java"))
        kotlin.directories.clear()
      } else {
        java.directories.add("src/sharedTest/java")
      }
    }
  }
}

ksp {
  arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
  coreLibraryDesugaring(libs.desugar.jdk.libs)
  implementation(platform(libs.androidx.compose.bom))
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.foundation)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.core.splashscreen)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  // Compose usa Espresso también bajo Robolectric; no depender del antiguo plugin de capturas.
  testImplementation(libs.androidx.espresso.core)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.androidx.room.testing)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  if (!devicePerformanceTest) {
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.runner)
  }
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  "ksp"(libs.androidx.room.compiler)
}
