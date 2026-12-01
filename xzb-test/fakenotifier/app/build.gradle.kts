plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.xzb.fakenotifier"
    compileSdk = 35

    defaultConfig {
        minSdk = 29
        targetSdk = 33
        versionCode = 1
        versionName = "1.0"
    }

    // 关键：用 productFlavors 把包名伪装成微信 / 支付宝，
    // 小账本的通知监听按包名过滤，这样发出去的通知会走真实解析链路。
    flavorDimensions += "channel"
    productFlavors {
        create("wechat") {
            dimension = "channel"
            applicationId = "com.tencent.mm"
            resValue("string", "who", "XZB 假微信")
        }
        create("alipay") {
            dimension = "channel"
            applicationId = "com.eg.android.AlipayGphone"
            resValue("string", "who", "XZB 假支付宝")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}
