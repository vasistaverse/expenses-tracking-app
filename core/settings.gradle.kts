// The core module is its own small Gradle build so its logic can be built and
// tested on any machine, with no Android SDK. The app includes it with includeBuild.
rootProject.name = "core"

dependencyResolutionManagement {
    repositories { mavenCentral() }
}
