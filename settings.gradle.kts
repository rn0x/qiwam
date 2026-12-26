pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "Qiwam"
include(":app")
// المرحلة 51: حِزَم أصول Play Asset Delivery (تُستضاف في متجر جوجل بلاي ولا تُدمج داخل APK).
include(":assetpacks:whisper_small")
include(":assetpacks:gemma_mmproj")
include(":assetpacks:gemma_llm_1")
include(":assetpacks:gemma_llm_2")
include(":assetpacks:gemma_llm_3")
