plugins {
    id("com.android.application")
}

android {
    namespace = "com.test.getapplist"
    compileSdk = 34
    buildToolsVersion = "34.0.0"

    defaultConfig {
        applicationId = "com.test.getapplist"
        minSdk = 34
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
}
configurations.all {
    resolutionStrategy {
        force ("org.jetbrains.kotlin:kotlin-stdlib:1.9.20")  // 使用最新稳定版
        force ("org.jetbrains.kotlin:kotlin-stdlib-jdk7:1.9.20")
        force ("org.jetbrains.kotlin:kotlin-stdlib-jdk8:1.9.20")
    }
}
dependencies {
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.appcompat:appcompat:1.6.1")
    implementation("com.google.android.material:material:1.9.0")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.1.5")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.5.1")
    implementation("org.apache.poi:poi:5.2.3")          // 基础功能（HSSFWorkbook 等）
    implementation("org.apache.poi:poi-ooxml:5.2.3")    // XSSFWorkbook 所需
    implementation("org.apache.xmlbeans:xmlbeans:5.1.1") // 必需依赖
}