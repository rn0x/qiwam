import groovy.json.JsonSlurper
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.kapt")
}

// توقيع الإصدار (المرحلة 51): build.json + qiwam.keystore في جذر المشروع.
// ⚠️ سريّان تماماً: build.json و qiwam.keystore (وأي *.keystore/*.jks) ممنوع نشرهما على GitHub أو أي مستودع/شات.
// build.example.json هو القالب الآمن الوحيد القابل للمشاركة. التفاصيل: docs/SIGNING_AND_PLAY_UPLOAD.md
val signingJsonFile = rootProject.file("build.json")
val signingValues: Map<*, *> = if (signingJsonFile.isFile) {
    @Suppress("UNCHECKED_CAST")
    (JsonSlurper().parse(signingJsonFile) as? Map<*, *>) ?: emptyMap<String, Any>()
} else {
    emptyMap<String, Any>()
}
val releaseRequested = gradle.startParameter.taskNames.any { it.contains("release", ignoreCase = true) }
if (releaseRequested && !signingJsonFile.isFile) {
    throw GradleException(
        "ملف التوقيع build.json غير موجود في جذر المشروع — انسخ build.example.json إلى build.json " +
            "وامنحه كلمات المرور، أو أنشئ المفتاح بالأمر الموثق في docs/SIGNING_AND_PLAY_UPLOAD.md"
    )
}
val releaseStoreFile = rootProject.file(
    (signingValues["storeFile"] as? String)?.takeIf { it.isNotBlank() } ?: "qiwam.keystore"
)
if (signingJsonFile.isFile && !releaseStoreFile.isFile) {
    throw GradleException("ملف المفتاح ${releaseStoreFile.name} غير موجود بجوار build.json — لا يمكن توقيع إصدار release")
}

android {
    namespace = "me.rn0x.qiwam"
    compileSdk = 36

    defaultConfig {
        applicationId = "me.rn0x.qiwam"
        minSdk = 26
        targetSdk = 36
        versionCode = 3
        versionName = "1.0.1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables { useSupportLibrary = true }
        ndk {
            // الأجهزة الحديثة arm64 + محاكي x86_64؛ متجر Play يوزّع الحزم حسب المعمارية تلقائياً
            abiFilters += listOf("arm64-v8a", "x86_64")
        }
    }

    androidResources {
        localeFilters += listOf("ar")
        // النماذج المدمجة ONNX تُخزَّن غير مضغوطة داخل APK لسرعة التجهيز عند أول تشغيل
        noCompress += listOf("onnx")
    }

    // المرحلة 51: حِزَم أصول Play Asset Delivery — يستضيفها متجر جوجل بلاي (لا تُدمج داخل APK).
    // ملفاتها تُجهَّز بـ tools/models/prepare_asset_packs.py قبل بناء AAB للنشر على Play.
    assetPacks.addAll(
        listOf(
            ":assetpacks:whisper_small",
            ":assetpacks:gemma_mmproj",
            ":assetpacks:gemma_llm_1",
            ":assetpacks:gemma_llm_2",
            ":assetpacks:gemma_llm_3"
        )
    )

    signingConfigs {
        if (signingJsonFile.isFile) {
            create("release") {
                storeFile = releaseStoreFile
                storePassword = signingValues["storePassword"] as? String ?: ""
                keyAlias = signingValues["keyAlias"] as? String ?: "qiwam"
                keyPassword = signingValues["keyPassword"] as? String ?: ""
            }
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            // التوقيع بمفتاح الرفع qiwam.keystore (Play App Signing يحتفظ بمفتاح التطبيق النهائي لدى جوجل)
            signingConfig = signingConfigs.findByName("release")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        freeCompilerArgs.addAll("-opt-in=kotlin.RequiresOptIn")
    }
}

kapt {
    arguments {
        arg("room.schemaLocation", "$projectDir/schemas")
    }
    correctErrorTypes = true
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.06.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended:1.7.8")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")

    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.1")
    implementation("androidx.navigation:navigation-compose:2.9.0")

    implementation("androidx.room:room-runtime:2.7.2")
    implementation("androidx.room:room-ktx:2.7.2")
    kapt("androidx.room:room-compiler:2.7.2")

    implementation("androidx.datastore:datastore-preferences:1.1.7")
    implementation("androidx.work:work-runtime-ktx:2.9.1")

    implementation("androidx.camera:camera-camera2:1.4.1")
    implementation("androidx.camera:camera-lifecycle:1.4.1")
    implementation("androidx.camera:camera-view:1.4.1")
    implementation("com.google.guava:listenablefuture:1.0")
    implementation("com.google.zxing:core:3.5.4")

    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.32.0")
    implementation("org.yaml:snakeyaml:2.2")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("com.google.code.gson:gson:2.11.0")
    implementation("androidx.health.connect:connect-client:1.1.0")
    // المرحلة 51: Play Asset Delivery لتوصيل نماذج GGUF/Whisper من متجر جوجل بلاي (fast-follow / on-demand)
    implementation("com.google.android.play:asset-delivery:2.3.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
}
