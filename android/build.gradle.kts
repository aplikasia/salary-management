buildscript {
    repositories {
        google()
        mavenCentral()
        maven { url = uri("https://developer.huawei.com/repo/") }
    }
    dependencies {
        classpath("com.android.tools.build:gradle:8.5.2")
        classpath("com.huawei.agconnect:agcp:1.9.1.301")
    }
}
plugins {
    id("com.android.application") apply false
    id("org.jetbrains.kotlin.android") version "1.9.24" apply false
}
