plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "com.todok.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.todok.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"

        // 카카오 네이티브 앱 키(앱 안에 들어가는 공개 값). 매니페스트 스킴 kakao{키} 와 KakaoSdk.init 에 쓰인다.
        val kakaoKey = "b8d88cf9f3eb1156ee99e2c82fbd1b63"
        buildConfigField("String", "KAKAO_NATIVE_APP_KEY", "\"$kakaoKey\"")
        manifestPlaceholders["KAKAO_NATIVE_APP_KEY"] = kakaoKey

        // 백엔드 서버 주소(끝에 / 필요). 개발 서버 URL 이 정해지면 여기만 바꾸고, ApiConfig.kt 의 ApiSwitch 에서 묶음별로 REAL 로 전환한다.
        buildConfigField("String", "API_BASE_URL", "\"https://todok-dev.duckdns.org/api/v1/\"")
    }

    buildTypes {
        debug {
            // true: 백엔드 없이 FakeRepository(목 데이터)로 동작. false: 서버 연동 모드(서버 또는 계약서 형식의 가짜 서버)
            buildConfigField("boolean", "USE_FAKE_DATA", "false")
            // true: 카카오 SDK 로 실제 로그인. false: 아래 DEV_KAKAO_TOKEN 사용(서버가 개발 모드일 때). 서버가 실제 카카오 검증을 켜면 true 로 바꾼다.
            buildConfigField("boolean", "USE_REAL_KAKAO", "false")
            // 서버가 개발 모드일 때 받는 카카오 로그인 토큰("mock:<숫자>"). 숫자를 바꾸면 다른 사용자로 로그인한다.
            // 개발·테스트용: 촬영용 계정(001, 시연 주인공)이 탈퇴 테스트로 지워지지 않게 쓰지 않은 번호를 쓴다. 촬영 직전에 mock:900000000001 로 바꾼다.
            // 008 은 가입 장면 촬영용으로 남겨 둔다. 001~006 · 009(운영자)로는 탈퇴 테스트를 하지 않는다.
            buildConfigField("String", "DEV_KAKAO_TOKEN", "\"mock:900000000010\"")
        }
        release {
            buildConfigField("boolean", "USE_FAKE_DATA", "false")
            buildConfigField("boolean", "USE_REAL_KAKAO", "true")
            buildConfigField("String", "DEV_KAKAO_TOKEN", "\"\"")
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)

    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)

    implementation(libs.media3.exoplayer)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.coil.compose)
    implementation(libs.kakao.user)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
