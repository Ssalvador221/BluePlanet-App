# BluePlanet Kotlin + Compose Rewrite Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Rewrite BluePlanet-App from Java/Views to Kotlin/Jetpack Compose with Clean Architecture (domain/data/presentation per feature), unifying the backend on Firestore and replacing the static splash with an animated rotating-planet scene.

**Architecture:** Each feature (`auth`, `user`, `media`, `feed`, `post`, `profile`, `splash`) has up to three layers — `domain` (pure Kotlin models, repository interfaces, use cases), `data` (Firebase-backed repository implementations), `presentation` (Hilt `ViewModel` exposing `StateFlow<UiState<T>>` + a Compose screen). Hilt wires everything; Navigation Compose drives a single `MainActivity`.

**Tech Stack:** Kotlin 2.0.21, Jetpack Compose (BOM 2024.12.01) + Material 3, Hilt 2.52, Navigation Compose 2.8.5, Firebase BOM 33.7.0 (Auth, Firestore, Storage — no Realtime Database), Coil 2.7.0, kotlinx-coroutines 1.9.0, JUnit4 + kotlinx-coroutines-test + Turbine + MockK for unit tests.

## Global Constraints

- Package/`applicationId`: `com.blueplanet.app` (replaces `com.example.saaplication`).
- `minSdk 28`, `targetSdk 34`, `compileSdk 34`, Java/Kotlin target 17.
- No Realtime Database — all reads/writes go through Firestore (`users/{uid}`, `posts/{postId}`).
- No like/comment feature — explicitly out of scope (see spec).
- `app/google-services.json` must never be committed — it is gitignored from Task 1 onward; each engineer supplies their own from their Firebase project.
- Every `XScreen` composable takes its `ViewModel` as a parameter defaulted to `hiltViewModel()`, so tests can inject a manually-constructed ViewModel without pulling in Hilt test infra.
- Error messages surfaced to the user stay in pt-BR, reusing the existing app's copy (e.g. "Preencha todos os campos solicitados!") wherever the old Java code already had an equivalent message.
- Spec reference: `docs/superpowers/specs/2026-07-19-kotlin-compose-rewrite-design.md`.

---

### Task 1: Firebase project + Gradle/Kotlin/Compose/Hilt migration, delete old Java sources

**Files:**
- Create (manual, outside git): Firebase console project, `app/google-services.json` (local only)
- Modify: `build.gradle` (root)
- Modify: `settings.gradle`
- Modify: `app/build.gradle`
- Modify: `gradle/wrapper/gradle-wrapper.properties`
- Modify: `app/src/main/AndroidManifest.xml`
- Modify: `.gitignore`
- Delete: `app/src/main/java/com/example/saaplication/Activities/` (all 9 `.java` files)
- Delete: `app/src/test/java/com/example/saaplication/ExampleUnitTest.java`
- Delete: `app/src/androidTest/java/com/example/saaplication/ExampleInstrumentedTest.java`
- Delete: `app/src/main/res/layout/`, `app/src/main/res/menu/`, `app/src/main/res/anim/`, `app/src/main/res/transition/`, `app/src/main/res/color/coloritens.xml` (entire contents — old View-based UI)
- Delete: `app/src/main/res/values/colors.xml`, `app/src/main/res/values/styles.xml`, `app/src/main/res/values/refs.xml`, `app/src/main/res/values/post_comment_icon.xml`, `app/src/main/res/values/themes.xml`, `app/src/main/res/values-night/themes.xml`
- Delete: `app/src/main/res/drawable/*` **except** `logo.png` (used by the launcher icon)
- Keep as-is: `app/src/main/res/font/*`, `app/src/main/res/values/font_certs.xml`, `app/src/main/res/values/preloaded_fonts.xml`, `app/src/main/res/values/strings.xml` (defines `app_name`, still referenced by the manifest), `app/src/main/res/mipmap-*/*`, `app/src/debug/*`, `app/src/main/res/xml/backup_rules.xml`, `app/src/main/res/xml/data_extraction_rules.xml` (referenced by the manifest's `dataExtractionRules`/`fullBackupContent`)

**Interfaces:**
- Produces: a module that compiles with Kotlin+Compose+Hilt enabled, package `com.blueplanet.app`, zero old Java sources, ready for Task 2 onward to add new Kotlin files. There is intentionally **no runnable UI yet** — `AndroidManifest.xml` will have an `<application>` tag with no `<activity>` until Task 14.

- [ ] **Step 1: Create a Firebase project (manual, cannot be automated)**

Go to https://console.firebase.google.com, create a new project (or confirm you still have access to `saandroid-ea059` — if not, create a fresh one). In the new project:
1. Add an Android app with package name `com.blueplanet.app`.
2. Download the generated `google-services.json`.
3. Enable **Authentication → Sign-in method → Email/Password**.
4. Enable **Firestore Database** (start in production mode; rules are set in Task 15).
5. Enable **Storage**.

Place the downloaded file at `app/google-services.json` (overwriting the old one). Do **not** commit it — Step 7 below adds it to `.gitignore`.

- [ ] **Step 2: Rewrite the root `build.gradle`**

```groovy
plugins {
    id 'com.android.application' version '8.7.2' apply false
    id 'org.jetbrains.kotlin.android' version '2.0.21' apply false
    id 'org.jetbrains.kotlin.plugin.compose' version '2.0.21' apply false
    id 'com.google.dagger.hilt.android' version '2.52' apply false
    id 'com.google.gms.google-services' version '4.4.2' apply false
}

task clean(type: Delete) {
    delete rootProject.buildDir
}
```

- [ ] **Step 3: Update `settings.gradle`**

Change line 15 from `rootProject.name = "SaAplication"` to `rootProject.name = "BluePlanetApp"`. Leave everything else in the file unchanged.

- [ ] **Step 4: Bump the Gradle wrapper**

Edit `gradle/wrapper/gradle-wrapper.properties`, changing the `distributionUrl` line to:

```properties
distributionUrl=https\://services.gradle.org/distributions/gradle-8.9-bin.zip
```

- [ ] **Step 5: Rewrite `app/build.gradle`**

```groovy
plugins {
    id 'com.android.application'
    id 'org.jetbrains.kotlin.android'
    id 'org.jetbrains.kotlin.plugin.compose'
    id 'com.google.dagger.hilt.android'
    id 'com.google.gms.google-services'
    id 'kotlin-kapt'
}

android {
    namespace 'com.blueplanet.app'
    compileSdk 34

    defaultConfig {
        applicationId "com.blueplanet.app"
        minSdk 28
        targetSdk 34
        versionCode 1
        versionName "2.0.0"

        testInstrumentationRunner "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            minifyEnabled false
            proguardFiles getDefaultProguardFile('proguard-android-optimize.txt'), 'proguard-rules.pro'
        }
    }

    compileOptions {
        sourceCompatibility JavaVersion.VERSION_17
        targetCompatibility JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose true
    }
}

dependencies {
    implementation platform('androidx.compose:compose-bom:2024.12.01')
    implementation 'androidx.compose.ui:ui'
    implementation 'androidx.compose.ui:ui-graphics'
    implementation 'androidx.compose.ui:ui-tooling-preview'
    implementation 'androidx.compose.material3:material3'
    implementation 'androidx.activity:activity-compose:1.9.3'
    implementation 'androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7'
    implementation 'androidx.lifecycle:lifecycle-runtime-compose:2.8.7'
    implementation 'androidx.navigation:navigation-compose:2.8.5'
    implementation 'androidx.core:core-ktx:1.15.0'
    implementation 'com.google.android.material:material:1.12.0'

    implementation 'com.google.dagger:hilt-android:2.52'
    kapt 'com.google.dagger:hilt-compiler:2.52'
    implementation 'androidx.hilt:hilt-navigation-compose:1.2.0'

    implementation platform('com.google.firebase:firebase-bom:33.7.0')
    implementation 'com.google.firebase:firebase-auth'
    implementation 'com.google.firebase:firebase-firestore'
    implementation 'com.google.firebase:firebase-storage'
    implementation 'org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.9.0'

    implementation 'io.coil-kt:coil-compose:2.7.0'

    testImplementation 'junit:junit:4.13.2'
    testImplementation 'org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0'
    testImplementation 'app.cash.turbine:turbine:1.2.0'
    testImplementation 'io.mockk:mockk:1.13.13'

    androidTestImplementation platform('androidx.compose:compose-bom:2024.12.01')
    androidTestImplementation 'androidx.compose.ui:ui-test-junit4'
    androidTestImplementation 'androidx.test.ext:junit:1.2.1'
    androidTestImplementation 'androidx.test.espresso:espresso-core:3.6.1'

    debugImplementation 'androidx.compose.ui:ui-tooling'
    debugImplementation 'androidx.compose.ui:ui-test-manifest'
}

kapt {
    correctErrorTypes true
}
```

- [ ] **Step 6: Replace `app/src/main/AndroidManifest.xml`**

```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:tools="http://schemas.android.com/tools">

    <application
        android:allowBackup="true"
        android:dataExtractionRules="@xml/data_extraction_rules"
        android:fullBackupContent="@xml/backup_rules"
        android:icon="@drawable/logo"
        android:label="@string/app_name"
        android:roundIcon="@drawable/logo"
        android:supportsRtl="true"
        android:enableOnBackInvokedCallback="true"
        android:theme="@style/Theme.BluePlanet"
        tools:targetApi="33">

        <meta-data
            android:name="preloaded_fonts"
            android:resource="@array/preloaded_fonts" />

    </application>

</manifest>
```

Note: `android:theme="@style/Theme.BluePlanet"` doesn't exist yet — Task 3 creates it. The app won't build a runnable APK until then, but `./gradlew compileDebugKotlin` and unit tests don't need a real theme resource to resolve at this stage since nothing references it yet at compile time for Kotlin/JVM tests (resource linking only matters for `assembleDebug`, which we don't require until Task 14).

- [ ] **Step 7: Add `google-services.json` to `.gitignore` and untrack it**

Append to the root `.gitignore`:

```gitignore

# Firebase config (per-developer, never committed)
app/google-services.json
```

Run:

```bash
git rm --cached app/google-services.json
```

Expected: `rm 'app/google-services.json'` — the file stays on disk (untracked) but is no longer version-controlled.

- [ ] **Step 8: Delete the old Java sources and resources**

```bash
git rm -r \
  app/src/main/java/com/example/saaplication/Activities \
  app/src/test/java/com/example/saaplication/ExampleUnitTest.java \
  app/src/androidTest/java/com/example/saaplication/ExampleInstrumentedTest.java \
  app/src/main/res/layout \
  app/src/main/res/menu \
  app/src/main/res/anim \
  app/src/main/res/transition \
  app/src/main/res/color/coloritens.xml \
  app/src/main/res/values/colors.xml \
  app/src/main/res/values/styles.xml \
  app/src/main/res/values/refs.xml \
  app/src/main/res/values/post_comment_icon.xml \
  app/src/main/res/values/themes.xml \
  app/src/main/res/values-night/themes.xml
```

Then delete every file under `app/src/main/res/drawable/` **except** `logo.png`:

```bash
cd app/src/main/res/drawable
git rm $(ls | grep -v '^logo.png$')
cd ../../../../../..
```

Expected: a long list of `rm '...'` lines, no errors.

- [ ] **Step 9: Verify the module still configures (no compile step yet — no Kotlin files exist)**

Run: `./gradlew :app:tasks --console=plain`
Expected: the task list prints without a Gradle configuration error (Hilt/Compose plugins resolve). It's fine — expected, even — if there's no `assembleDebug` output to inspect yet; we're only confirming Gradle *configuration* succeeds, not that it fully assembles.

- [ ] **Step 10: Commit**

```bash
git add -A
git commit -m "chore: migrate Gradle to Kotlin/Compose/Hilt, rename package to com.blueplanet.app, remove old Java sources"
```

---

### Task 2: Core layer — `Result`, `UiState`, domain models, test infra

**Files:**
- Create: `app/src/main/java/com/blueplanet/app/core/Result.kt`
- Create: `app/src/main/java/com/blueplanet/app/core/UiState.kt`
- Create: `app/src/main/java/com/blueplanet/app/core/model/User.kt`
- Create: `app/src/main/java/com/blueplanet/app/core/model/Post.kt`
- Create: `app/src/main/java/com/blueplanet/app/BluePlanetApplication.kt`
- Create: `app/src/test/java/com/blueplanet/app/MainDispatcherRule.kt`
- Test: `app/src/test/java/com/blueplanet/app/core/ResultTest.kt`

**Interfaces:**
- Produces: `Result<out T>` (`Result.Success<T>(data: T)`, `Result.Failure(error: Throwable)`) with `onSuccess`/`onFailure` extensions; `UiState<out T>` (`UiState.Idle`, `UiState.Loading`, `UiState.Success<T>(data: T)`, `UiState.Error(message: String)`); `User(uid: String, name: String, photoUrl: String?)`; `Post(id: String, title: String, description: String, imageUrl: String, authorUid: String, authorName: String, createdAtMillis: Long)`; `MainDispatcherRule` (JUnit `TestWatcher`) for every later ViewModel test.

- [ ] **Step 1: Write the failing test for `Result`**

```kotlin
package com.blueplanet.app.core

import org.junit.Assert.assertEquals
import org.junit.Test

class ResultTest {

    @Test
    fun `onSuccess runs action with data when Success`() {
        val result: Result<Int> = Result.Success(42)
        var captured = 0

        result.onSuccess { captured = it }

        assertEquals(42, captured)
    }

    @Test
    fun `onSuccess does not run action when Failure`() {
        val result: Result<Int> = Result.Failure(IllegalStateException("boom"))
        var captured = -1

        result.onSuccess { captured = it }

        assertEquals(-1, captured)
    }

    @Test
    fun `onFailure runs action with error when Failure`() {
        val error = IllegalStateException("boom")
        val result: Result<Int> = Result.Failure(error)
        var captured: Throwable? = null

        result.onFailure { captured = it }

        assertEquals(error, captured)
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests "com.blueplanet.app.core.ResultTest"`
Expected: FAIL — compilation error, `Result` is unresolved.

- [ ] **Step 3: Implement `Result`**

```kotlin
package com.blueplanet.app.core

sealed class Result<out T> {
    data class Success<T>(val data: T) : Result<T>()
    data class Failure(val error: Throwable) : Result<Nothing>()
}

inline fun <T> Result<T>.onSuccess(action: (T) -> Unit): Result<T> {
    if (this is Result.Success) action(data)
    return this
}

inline fun <T> Result<T>.onFailure(action: (Throwable) -> Unit): Result<T> {
    if (this is Result.Failure) action(error)
    return this
}
```

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew :app:testDebugUnitTest --tests "com.blueplanet.app.core.ResultTest"`
Expected: PASS (3 tests).

- [ ] **Step 5: Implement `UiState` (no dedicated test — it's a plain data holder exercised indirectly by every ViewModel test from Task 7 onward)**

```kotlin
package com.blueplanet.app.core

sealed class UiState<out T> {
    data object Idle : UiState<Nothing>()
    data object Loading : UiState<Nothing>()
    data class Success<T>(val data: T) : UiState<T>()
    data class Error(val message: String) : UiState<Nothing>()
}
```

- [ ] **Step 6: Implement the domain models**

```kotlin
package com.blueplanet.app.core.model

data class User(
    val uid: String,
    val name: String,
    val photoUrl: String?,
)
```

```kotlin
package com.blueplanet.app.core.model

data class Post(
    val id: String,
    val title: String,
    val description: String,
    val imageUrl: String,
    val authorUid: String,
    val authorName: String,
    val createdAtMillis: Long,
)
```

- [ ] **Step 7: Create the Hilt `Application` class**

```kotlin
package com.blueplanet.app

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class BluePlanetApplication : Application()
```

There's no `android:name` entry in `AndroidManifest.xml` for it yet — add `android:name=".BluePlanetApplication"` to the `<application>` tag now:

Modify `app/src/main/AndroidManifest.xml`, changing the opening `<application` tag to include the new attribute:

```xml
    <application
        android:name=".BluePlanetApplication"
        android:allowBackup="true"
```

- [ ] **Step 8: Create the shared test dispatcher rule**

```kotlin
package com.blueplanet.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
    private val testDispatcher: TestDispatcher = StandardTestDispatcher(),
) : TestWatcher() {
    override fun starting(description: Description) {
        Dispatchers.setMain(testDispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}
```

- [ ] **Step 9: Run the full unit test suite**

Run: `./gradlew :app:testDebugUnitTest`
Expected: BUILD SUCCESSFUL, 3 tests passed.

- [ ] **Step 10: Commit**

```bash
git add app/src/main/java/com/blueplanet/app/core \
        app/src/main/java/com/blueplanet/app/BluePlanetApplication.kt \
        app/src/main/AndroidManifest.xml \
        app/src/test/java/com/blueplanet/app/MainDispatcherRule.kt \
        app/src/test/java/com/blueplanet/app/core/ResultTest.kt
git commit -m "feat: add core Result/UiState types, domain models, and Hilt Application"
```

### Task 3: Material 3 theme

**Files:**
- Create: `app/src/main/java/com/blueplanet/app/core/theme/Color.kt`
- Create: `app/src/main/java/com/blueplanet/app/core/theme/Type.kt`
- Create: `app/src/main/java/com/blueplanet/app/core/theme/Theme.kt`
- Create: `app/src/main/res/values/themes.xml`
- Reuse (no change): `app/src/main/res/font/abeezee.xml` (kept by Task 1, referenced directly as `R.font.abeezee`)

**Interfaces:**
- Consumes: nothing from earlier tasks.
- Produces: `@Composable fun BluePlanetTheme(content: @Composable () -> Unit)`, color constants (`BluePlanetPrimary`, `BluePlanetPrimaryDark`, `BluePlanetSecondary`, `BluePlanetSurfaceDark`, `BluePlanetError`) used by the Task 13 splash animation; XML style `Theme.BluePlanet` referenced by the manifest since Task 1.

No unit test for this task — it's pure visual configuration, verified visually once Task 14 makes the app runnable. `./gradlew :app:testDebugUnitTest` must still pass (regression check that nothing else broke).

- [ ] **Step 1: Colors**

```kotlin
package com.blueplanet.app.core.theme

import androidx.compose.ui.graphics.Color

val BluePlanetPrimary = Color(0xFF2196F3)
val BluePlanetPrimaryDark = Color(0xFF0069C0)
val BluePlanetSecondary = Color(0xFF03DAC5)
val BluePlanetBackground = Color(0xFFF5F7FA)
val BluePlanetSurfaceDark = Color(0xFF0B1026)
val BluePlanetError = Color(0xFFF44336)
```

- [ ] **Step 2: Typography, reusing the app's existing font family**

The project already ships `app/src/main/res/font/abeezee.xml` and `.ttf` files (`freshman.ttf`, `impacted.ttf`) plus `app/src/main/res/values/font_certs.xml` / `preloaded_fonts.xml`. Reuse `abeezee` for body text to keep the app's typographic identity:

```kotlin
package com.blueplanet.app.core.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import com.blueplanet.app.R

val BluePlanetFontFamily = FontFamily(Font(R.font.abeezee))

val BluePlanetTypography = Typography(
    headlineMedium = TextStyle(fontFamily = BluePlanetFontFamily, fontSize = 28.sp),
    titleLarge = TextStyle(fontFamily = BluePlanetFontFamily, fontSize = 22.sp),
    bodyLarge = TextStyle(fontFamily = BluePlanetFontFamily, fontSize = 16.sp),
    bodyMedium = TextStyle(fontFamily = BluePlanetFontFamily, fontSize = 14.sp),
    labelLarge = TextStyle(fontFamily = BluePlanetFontFamily, fontSize = 14.sp),
)
```

- [ ] **Step 3: Theme composable**

```kotlin
package com.blueplanet.app.core.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val BluePlanetColorScheme = lightColorScheme(
    primary = BluePlanetPrimary,
    onPrimary = Color.White,
    secondary = BluePlanetSecondary,
    onSecondary = Color.White,
    background = BluePlanetBackground,
    error = BluePlanetError,
)

@Composable
fun BluePlanetTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BluePlanetColorScheme,
        typography = BluePlanetTypography,
        content = content,
    )
}
```

- [ ] **Step 4: XML theme for the manifest's `android:theme`**

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <style name="Theme.BluePlanet" parent="Theme.Material3.DayNight.NoActionBar">
        <item name="android:statusBarColor">@android:color/transparent</item>
        <item name="android:windowLightStatusBar">true</item>
    </style>
</resources>
```

- [ ] **Step 5: Run the regression test suite**

Run: `./gradlew :app:testDebugUnitTest`
Expected: BUILD SUCCESSFUL, same 3 tests passing as Task 2 (this task adds no new unit tests).

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/com/blueplanet/app/core/theme app/src/main/res/values/themes.xml
git commit -m "feat: add Material 3 theme reusing the app's existing typography"
```

---

### Task 4: Auth & User domain + data

**Files:**
- Create: `app/src/main/java/com/blueplanet/app/auth/domain/AuthRepository.kt`
- Create: `app/src/main/java/com/blueplanet/app/auth/domain/LoginUseCase.kt`
- Create: `app/src/main/java/com/blueplanet/app/auth/domain/RegisterUseCase.kt`
- Create: `app/src/main/java/com/blueplanet/app/auth/domain/LogoutUseCase.kt`
- Create: `app/src/main/java/com/blueplanet/app/auth/domain/ObserveAuthStateUseCase.kt`
- Create: `app/src/main/java/com/blueplanet/app/auth/data/FirebaseAuthRepositoryImpl.kt`
- Create: `app/src/main/java/com/blueplanet/app/user/domain/UserRepository.kt`
- Create: `app/src/main/java/com/blueplanet/app/user/domain/ObserveUserProfileUseCase.kt`
- Create: `app/src/main/java/com/blueplanet/app/user/domain/UpdateUserProfileUseCase.kt`
- Create: `app/src/main/java/com/blueplanet/app/user/data/FirestoreUserRepositoryImpl.kt`
- Create: `app/src/main/java/com/blueplanet/app/di/FirebaseModule.kt`
- Create: `app/src/main/java/com/blueplanet/app/di/RepositoryModule.kt`
- Test: `app/src/test/java/com/blueplanet/app/auth/domain/LoginUseCaseTest.kt`
- Test: `app/src/test/java/com/blueplanet/app/auth/domain/RegisterUseCaseTest.kt`
- Test: `app/src/test/java/com/blueplanet/app/user/domain/UpdateUserProfileUseCaseTest.kt`

**Interfaces:**
- Consumes: `Result` (Task 2).
- Produces: `AuthRepository` (`currentUserId: String?`, `observeAuthState(): Flow<Boolean>`, `suspend fun login(email: String, password: String): Result<Unit>`, `suspend fun register(email: String, password: String): Result<String>`, `fun logout()`); `LoginUseCase`/`RegisterUseCase`/`LogoutUseCase`/`ObserveAuthStateUseCase` (all `@Inject constructor`, all `operator fun invoke(...)`); `UserRepository` (`fun observeUser(uid: String): Flow<User>`, `suspend fun createProfile(uid: String, name: String): Result<Unit>`, `suspend fun updateProfile(uid: String, name: String, photoUrl: String?): Result<Unit>`); `ObserveUserProfileUseCase`/`UpdateUserProfileUseCase`. These four use cases and two repository interfaces are consumed by every later feature task.

- [ ] **Step 1: `AuthRepository` interface**

```kotlin
package com.blueplanet.app.auth.domain

import com.blueplanet.app.core.Result
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    val currentUserId: String?
    fun observeAuthState(): Flow<Boolean>
    suspend fun login(email: String, password: String): Result<Unit>
    suspend fun register(email: String, password: String): Result<String>
    fun logout()
}
```

- [ ] **Step 2: `UserRepository` interface**

```kotlin
package com.blueplanet.app.user.domain

import com.blueplanet.app.core.Result
import com.blueplanet.app.core.model.User
import kotlinx.coroutines.flow.Flow

interface UserRepository {
    fun observeUser(uid: String): Flow<User>
    suspend fun createProfile(uid: String, name: String): Result<Unit>
    suspend fun updateProfile(uid: String, name: String, photoUrl: String?): Result<Unit>
}
```

- [ ] **Step 3: Write the failing test for `LoginUseCase`**

```kotlin
package com.blueplanet.app.auth.domain

import com.blueplanet.app.core.Result
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeAuthRepository(
    private val loginResult: Result<Unit> = Result.Success(Unit),
) : AuthRepository {
    override val currentUserId: String? = "fake-uid"
    var lastEmail: String? = null
    var lastPassword: String? = null

    override fun observeAuthState(): Flow<Boolean> = flowOf(true)

    override suspend fun login(email: String, password: String): Result<Unit> {
        lastEmail = email
        lastPassword = password
        return loginResult
    }

    override suspend fun register(email: String, password: String): Result<String> =
        Result.Success("fake-uid")

    override fun logout() = Unit
}

class LoginUseCaseTest {

    @Test
    fun `blank email fails without calling the repository`() = runTest {
        val repository = FakeAuthRepository()
        val useCase = LoginUseCase(repository)

        val result = useCase(email = "", password = "123456")

        assertTrue(result is Result.Failure)
        assertEquals(null, repository.lastEmail)
    }

    @Test
    fun `valid credentials delegate to the repository`() = runTest {
        val repository = FakeAuthRepository()
        val useCase = LoginUseCase(repository)

        val result = useCase(email = "a@b.com", password = "123456")

        assertTrue(result is Result.Success)
        assertEquals("a@b.com", repository.lastEmail)
    }
}
```

- [ ] **Step 4: Run test to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests "com.blueplanet.app.auth.domain.LoginUseCaseTest"`
Expected: FAIL — `LoginUseCase` is unresolved.

- [ ] **Step 5: Implement `LoginUseCase`, `RegisterUseCase`, `LogoutUseCase`, `ObserveAuthStateUseCase`**

```kotlin
package com.blueplanet.app.auth.domain

import com.blueplanet.app.core.Result
import javax.inject.Inject

class LoginUseCase @Inject constructor(
    private val authRepository: AuthRepository,
) {
    suspend operator fun invoke(email: String, password: String): Result<Unit> {
        if (email.isBlank() || password.isBlank()) {
            return Result.Failure(IllegalArgumentException("Preencha todos os campos solicitados!"))
        }
        return authRepository.login(email, password)
    }
}
```

```kotlin
package com.blueplanet.app.auth.domain

import com.blueplanet.app.core.Result
import com.blueplanet.app.user.domain.UserRepository
import javax.inject.Inject

class RegisterUseCase @Inject constructor(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
) {
    suspend operator fun invoke(name: String, email: String, password: String): Result<Unit> {
        if (name.isBlank() || email.isBlank() || password.isBlank()) {
            return Result.Failure(IllegalArgumentException("Preencha todos os campos solicitados!"))
        }
        return when (val registerResult = authRepository.register(email, password)) {
            is Result.Success -> userRepository.createProfile(uid = registerResult.data, name = name)
            is Result.Failure -> Result.Failure(registerResult.error)
        }
    }
}
```

```kotlin
package com.blueplanet.app.auth.domain

import javax.inject.Inject

class LogoutUseCase @Inject constructor(
    private val authRepository: AuthRepository,
) {
    operator fun invoke() = authRepository.logout()
}
```

```kotlin
package com.blueplanet.app.auth.domain

import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

class ObserveAuthStateUseCase @Inject constructor(
    private val authRepository: AuthRepository,
) {
    operator fun invoke(): Flow<Boolean> = authRepository.observeAuthState()
}
```

- [ ] **Step 6: Run test to verify it passes**

Run: `./gradlew :app:testDebugUnitTest --tests "com.blueplanet.app.auth.domain.LoginUseCaseTest"`
Expected: PASS (2 tests).

- [ ] **Step 7: Write and pass the `RegisterUseCase` test**

```kotlin
package com.blueplanet.app.auth.domain

import com.blueplanet.app.core.Result
import com.blueplanet.app.user.domain.UserRepository
import com.blueplanet.app.core.model.User
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeAuthRepository : AuthRepository {
    override val currentUserId: String? = null
    override fun observeAuthState(): Flow<Boolean> = flowOf(false)
    override suspend fun login(email: String, password: String): Result<Unit> = Result.Success(Unit)
    override suspend fun register(email: String, password: String): Result<String> = Result.Success("new-uid")
    override fun logout() = Unit
}

private class FakeUserRepository : UserRepository {
    var createdUid: String? = null
    var createdName: String? = null

    override fun observeUser(uid: String): Flow<User> = flowOf(User(uid, "", null))

    override suspend fun createProfile(uid: String, name: String): Result<Unit> {
        createdUid = uid
        createdName = name
        return Result.Success(Unit)
    }

    override suspend fun updateProfile(uid: String, name: String, photoUrl: String?): Result<Unit> =
        Result.Success(Unit)
}

class RegisterUseCaseTest {

    @Test
    fun `successful auth registration creates the Firestore profile`() = runTest {
        val authRepository = FakeAuthRepository()
        val userRepository = FakeUserRepository()
        val useCase = RegisterUseCase(authRepository, userRepository)

        val result = useCase(name = "João", email = "joao@x.com", password = "123456")

        assertTrue(result is Result.Success)
        assertTrue(userRepository.createdUid == "new-uid")
        assertTrue(userRepository.createdName == "João")
    }

    @Test
    fun `blank name fails before touching either repository`() = runTest {
        val userRepository = FakeUserRepository()
        val useCase = RegisterUseCase(FakeAuthRepository(), userRepository)

        val result = useCase(name = "", email = "joao@x.com", password = "123456")

        assertTrue(result is Result.Failure)
        assertTrue(userRepository.createdUid == null)
    }
}
```

Run: `./gradlew :app:testDebugUnitTest --tests "com.blueplanet.app.auth.domain.RegisterUseCaseTest"`
Expected: PASS (2 tests).

- [ ] **Step 8: Implement `ObserveUserProfileUseCase` and `UpdateUserProfileUseCase`, with a failing-then-passing test for the latter**

```kotlin
package com.blueplanet.app.user.domain

import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import com.blueplanet.app.core.model.User

class ObserveUserProfileUseCase @Inject constructor(
    private val userRepository: UserRepository,
) {
    operator fun invoke(uid: String): Flow<User> = userRepository.observeUser(uid)
}
```

```kotlin
package com.blueplanet.app.user.domain

import com.blueplanet.app.core.Result
import javax.inject.Inject

class UpdateUserProfileUseCase @Inject constructor(
    private val userRepository: UserRepository,
) {
    suspend operator fun invoke(uid: String, name: String, photoUrl: String?): Result<Unit> {
        if (name.isBlank()) {
            return Result.Failure(IllegalArgumentException("Nome não pode ser vazio!"))
        }
        return userRepository.updateProfile(uid, name, photoUrl)
    }
}
```

```kotlin
package com.blueplanet.app.user.domain

import com.blueplanet.app.core.Result
import com.blueplanet.app.core.model.User
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeUserRepository : UserRepository {
    var updatedName: String? = null

    override fun observeUser(uid: String): Flow<User> = flowOf(User(uid, "old-name", null))
    override suspend fun createProfile(uid: String, name: String): Result<Unit> = Result.Success(Unit)

    override suspend fun updateProfile(uid: String, name: String, photoUrl: String?): Result<Unit> {
        updatedName = name
        return Result.Success(Unit)
    }
}

class UpdateUserProfileUseCaseTest {

    @Test
    fun `updates the name when non-blank`() = runTest {
        val repository = FakeUserRepository()
        val useCase = UpdateUserProfileUseCase(repository)

        val result = useCase(uid = "u1", name = "Novo Nome", photoUrl = null)

        assertTrue(result is Result.Success)
        assertTrue(repository.updatedName == "Novo Nome")
    }

    @Test
    fun `rejects a blank name`() = runTest {
        val repository = FakeUserRepository()
        val useCase = UpdateUserProfileUseCase(repository)

        val result = useCase(uid = "u1", name = "  ", photoUrl = null)

        assertTrue(result is Result.Failure)
        assertTrue(repository.updatedName == null)
    }
}
```

Run: `./gradlew :app:testDebugUnitTest --tests "com.blueplanet.app.user.domain.UpdateUserProfileUseCaseTest"`
Expected: PASS (2 tests).

- [ ] **Step 9: Implement `FirebaseAuthRepositoryImpl`**

```kotlin
package com.blueplanet.app.auth.data

import com.blueplanet.app.auth.domain.AuthRepository
import com.blueplanet.app.core.Result
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

class FirebaseAuthRepositoryImpl @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
) : AuthRepository {

    override val currentUserId: String?
        get() = firebaseAuth.currentUser?.uid

    override fun observeAuthState(): Flow<Boolean> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            trySend(auth.currentUser != null)
        }
        firebaseAuth.addAuthStateListener(listener)
        awaitClose { firebaseAuth.removeAuthStateListener(listener) }
    }

    override suspend fun login(email: String, password: String): Result<Unit> = try {
        firebaseAuth.signInWithEmailAndPassword(email, password).await()
        Result.Success(Unit)
    } catch (e: Exception) {
        Result.Failure(e)
    }

    override suspend fun register(email: String, password: String): Result<String> = try {
        val authResult = firebaseAuth.createUserWithEmailAndPassword(email, password).await()
        val uid = authResult.user?.uid
        if (uid != null) Result.Success(uid) else Result.Failure(IllegalStateException("Erro ao cadastrar Usuário!"))
    } catch (e: Exception) {
        Result.Failure(e)
    }

    override fun logout() = firebaseAuth.signOut()
}
```

- [ ] **Step 10: Implement `FirestoreUserRepositoryImpl`**

```kotlin
package com.blueplanet.app.user.data

import com.blueplanet.app.core.Result
import com.blueplanet.app.core.model.User
import com.blueplanet.app.user.domain.UserRepository
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

class FirestoreUserRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore,
) : UserRepository {

    private fun usersCollection() = firestore.collection("users")

    override fun observeUser(uid: String): Flow<User> = callbackFlow {
        val registration = usersCollection().document(uid).addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            if (snapshot != null && snapshot.exists()) {
                trySend(
                    User(
                        uid = uid,
                        name = snapshot.getString("name").orEmpty(),
                        photoUrl = snapshot.getString("photoUrl"),
                    ),
                )
            }
        }
        awaitClose { registration.remove() }
    }

    override suspend fun createProfile(uid: String, name: String): Result<Unit> = try {
        val data = mapOf(
            "name" to name,
            "photoUrl" to null,
            "createdAt" to FieldValue.serverTimestamp(),
        )
        usersCollection().document(uid).set(data).await()
        Result.Success(Unit)
    } catch (e: Exception) {
        Result.Failure(e)
    }

    override suspend fun updateProfile(uid: String, name: String, photoUrl: String?): Result<Unit> = try {
        val data = mapOf("name" to name, "photoUrl" to photoUrl)
        usersCollection().document(uid).set(data, SetOptions.merge()).await()
        Result.Success(Unit)
    } catch (e: Exception) {
        Result.Failure(e)
    }
}
```

- [ ] **Step 11: Hilt modules**

```kotlin
package com.blueplanet.app.di

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object FirebaseModule {

    @Provides
    @Singleton
    fun provideFirebaseAuth(): FirebaseAuth = FirebaseAuth.getInstance()

    @Provides
    @Singleton
    fun provideFirestore(): FirebaseFirestore = FirebaseFirestore.getInstance()

    @Provides
    @Singleton
    fun provideFirebaseStorage(): FirebaseStorage = FirebaseStorage.getInstance()
}
```

```kotlin
package com.blueplanet.app.di

import com.blueplanet.app.auth.data.FirebaseAuthRepositoryImpl
import com.blueplanet.app.auth.domain.AuthRepository
import com.blueplanet.app.user.data.FirestoreUserRepositoryImpl
import com.blueplanet.app.user.domain.UserRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindAuthRepository(impl: FirebaseAuthRepositoryImpl): AuthRepository

    @Binds
    @Singleton
    abstract fun bindUserRepository(impl: FirestoreUserRepositoryImpl): UserRepository
}
```

- [ ] **Step 12: Run the full unit test suite**

Run: `./gradlew :app:testDebugUnitTest`
Expected: BUILD SUCCESSFUL, 9 tests passed (3 from Task 2 + 6 new).

- [ ] **Step 13: Commit**

```bash
git add app/src/main/java/com/blueplanet/app/auth app/src/main/java/com/blueplanet/app/user app/src/main/java/com/blueplanet/app/di app/src/test/java/com/blueplanet/app/auth app/src/test/java/com/blueplanet/app/user
git commit -m "feat: add auth and user profile domain/data layers with Hilt bindings"
```

---

### Task 5: Media (image upload) domain + data

**Files:**
- Create: `app/src/main/java/com/blueplanet/app/media/domain/ImageRepository.kt`
- Create: `app/src/main/java/com/blueplanet/app/media/domain/UploadImageUseCase.kt`
- Create: `app/src/main/java/com/blueplanet/app/media/data/FirebaseStorageImageRepositoryImpl.kt`
- Modify: `app/src/main/java/com/blueplanet/app/di/RepositoryModule.kt`
- Test: `app/src/test/java/com/blueplanet/app/media/domain/UploadImageUseCaseTest.kt`

**Interfaces:**
- Consumes: `Result` (Task 2).
- Produces: `ImageRepository` (`suspend fun upload(uri: Uri, folder: String): Result<String>`), `UploadImageUseCase` (`@Inject constructor`, `suspend operator fun invoke(uri: Uri, folder: String): Result<String>`) — consumed by Task 6 (`CreatePostUseCase`) and Task 12 (profile photo update).

- [ ] **Step 1: `ImageRepository` interface**

```kotlin
package com.blueplanet.app.media.domain

import android.net.Uri
import com.blueplanet.app.core.Result

interface ImageRepository {
    suspend fun upload(uri: Uri, folder: String): Result<String>
}
```

- [ ] **Step 2: Write the failing test for `UploadImageUseCase`**

```kotlin
package com.blueplanet.app.media.domain

import android.net.Uri
import com.blueplanet.app.core.Result
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeImageRepository(private val result: Result<String>) : ImageRepository {
    var lastFolder: String? = null

    override suspend fun upload(uri: Uri, folder: String): Result<String> {
        lastFolder = folder
        return result
    }
}

class UploadImageUseCaseTest {

    @Test
    fun `delegates to the repository and returns the download url`() = runTest {
        val repository = FakeImageRepository(Result.Success("https://example.com/img.jpg"))
        val useCase = UploadImageUseCase(repository)

        val result = useCase(mockk<Uri>(relaxed = true), folder = "post_images")

        assertTrue(result is Result.Success)
        assertEquals("https://example.com/img.jpg", (result as Result.Success).data)
        assertEquals("post_images", repository.lastFolder)
    }
}
```

- [ ] **Step 3: Run test to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests "com.blueplanet.app.media.domain.UploadImageUseCaseTest"`
Expected: FAIL — `UploadImageUseCase` is unresolved.

- [ ] **Step 4: Implement `UploadImageUseCase`**

```kotlin
package com.blueplanet.app.media.domain

import android.net.Uri
import com.blueplanet.app.core.Result
import javax.inject.Inject

class UploadImageUseCase @Inject constructor(
    private val imageRepository: ImageRepository,
) {
    suspend operator fun invoke(uri: Uri, folder: String): Result<String> =
        imageRepository.upload(uri, folder)
}
```

- [ ] **Step 5: Run test to verify it passes**

Run: `./gradlew :app:testDebugUnitTest --tests "com.blueplanet.app.media.domain.UploadImageUseCaseTest"`
Expected: PASS (1 test).

- [ ] **Step 6: Implement `FirebaseStorageImageRepositoryImpl`**

```kotlin
package com.blueplanet.app.media.data

import android.net.Uri
import com.blueplanet.app.core.Result
import com.blueplanet.app.media.domain.ImageRepository
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.tasks.await
import java.util.UUID
import javax.inject.Inject

class FirebaseStorageImageRepositoryImpl @Inject constructor(
    private val storage: FirebaseStorage,
) : ImageRepository {

    override suspend fun upload(uri: Uri, folder: String): Result<String> = try {
        val fileName = UUID.randomUUID().toString()
        val ref = storage.reference.child(folder).child(fileName)
        ref.putFile(uri).await()
        val downloadUrl = ref.downloadUrl.await()
        Result.Success(downloadUrl.toString())
    } catch (e: Exception) {
        Result.Failure(e)
    }
}
```

- [ ] **Step 7: Bind it in `RepositoryModule`**

Modify `app/src/main/java/com/blueplanet/app/di/RepositoryModule.kt`, adding the import and binding:

```kotlin
import com.blueplanet.app.media.data.FirebaseStorageImageRepositoryImpl
import com.blueplanet.app.media.domain.ImageRepository
```

```kotlin
    @Binds
    @Singleton
    abstract fun bindImageRepository(impl: FirebaseStorageImageRepositoryImpl): ImageRepository
```

(add this method inside the existing `RepositoryModule` abstract class, alongside `bindAuthRepository`/`bindUserRepository`)

- [ ] **Step 8: Run the full unit test suite**

Run: `./gradlew :app:testDebugUnitTest`
Expected: BUILD SUCCESSFUL, 10 tests passed.

- [ ] **Step 9: Commit**

```bash
git add app/src/main/java/com/blueplanet/app/media app/src/main/java/com/blueplanet/app/di/RepositoryModule.kt app/src/test/java/com/blueplanet/app/media
git commit -m "feat: add image upload domain/data layer backed by Firebase Storage"
```

### Task 6: Feed & Post domain + data

**Files:**
- Create: `app/src/main/java/com/blueplanet/app/feed/domain/PostRepository.kt`
- Create: `app/src/main/java/com/blueplanet/app/feed/domain/ObserveFeedUseCase.kt`
- Create: `app/src/main/java/com/blueplanet/app/feed/domain/GetPostUseCase.kt`
- Create: `app/src/main/java/com/blueplanet/app/feed/domain/DeletePostUseCase.kt`
- Create: `app/src/main/java/com/blueplanet/app/post/domain/CreatePostUseCase.kt`
- Create: `app/src/main/java/com/blueplanet/app/feed/data/FirestorePostRepositoryImpl.kt`
- Modify: `app/src/main/java/com/blueplanet/app/di/RepositoryModule.kt`
- Test: `app/src/test/java/com/blueplanet/app/feed/domain/ObserveFeedUseCaseTest.kt`
- Test: `app/src/test/java/com/blueplanet/app/feed/domain/DeletePostUseCaseTest.kt`
- Test: `app/src/test/java/com/blueplanet/app/post/domain/CreatePostUseCaseTest.kt`

**Interfaces:**
- Consumes: `Result` (Task 2), `Post` (Task 2), `UploadImageUseCase` (Task 5).
- Produces: `PostRepository` (`fun observeFeed(): Flow<List<Post>>`, `fun observePost(postId: String): Flow<Post?>`, `suspend fun createPost(title: String, description: String, imageUrl: String, authorUid: String, authorName: String): Result<Unit>`, `suspend fun deletePost(postId: String): Result<Unit>`); `ObserveFeedUseCase` (`operator fun invoke(): Flow<List<Post>>`), `GetPostUseCase` (`operator fun invoke(postId: String): Flow<Post?>`), `DeletePostUseCase` (`suspend operator fun invoke(postId: String): Result<Unit>`), `CreatePostUseCase` (`suspend operator fun invoke(title: String, description: String, imageUri: Uri, authorUid: String, authorName: String): Result<Unit>`) — all four consumed by Tasks 9–11.

- [ ] **Step 1: `PostRepository` interface**

```kotlin
package com.blueplanet.app.feed.domain

import com.blueplanet.app.core.Result
import com.blueplanet.app.core.model.Post
import kotlinx.coroutines.flow.Flow

interface PostRepository {
    fun observeFeed(): Flow<List<Post>>
    fun observePost(postId: String): Flow<Post?>
    suspend fun createPost(
        title: String,
        description: String,
        imageUrl: String,
        authorUid: String,
        authorName: String,
    ): Result<Unit>
    suspend fun deletePost(postId: String): Result<Unit>
}
```

- [ ] **Step 2: Write the failing test for `ObserveFeedUseCase`**

```kotlin
package com.blueplanet.app.feed.domain

import com.blueplanet.app.core.Result
import com.blueplanet.app.core.model.Post
import app.cash.turbine.test
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

private val samplePost = Post(
    id = "p1",
    title = "Título",
    description = "Descrição",
    imageUrl = "https://example.com/i.jpg",
    authorUid = "u1",
    authorName = "João",
    createdAtMillis = 0L,
)

private class FakePostRepository(
    private val feed: List<Post> = listOf(samplePost),
) : PostRepository {
    override fun observeFeed(): Flow<List<Post>> = flowOf(feed)
    override fun observePost(postId: String): Flow<Post?> = flowOf(feed.find { it.id == postId })
    override suspend fun createPost(
        title: String,
        description: String,
        imageUrl: String,
        authorUid: String,
        authorName: String,
    ): Result<Unit> = Result.Success(Unit)
    override suspend fun deletePost(postId: String): Result<Unit> = Result.Success(Unit)
}

class ObserveFeedUseCaseTest {

    @Test
    fun `emits the repository's feed`() = runTest {
        val useCase = ObserveFeedUseCase(FakePostRepository())

        useCase().test {
            assertEquals(listOf(samplePost), awaitItem())
            awaitComplete()
        }
    }
}
```

- [ ] **Step 3: Run test to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests "com.blueplanet.app.feed.domain.ObserveFeedUseCaseTest"`
Expected: FAIL — `ObserveFeedUseCase` and `GetPostUseCase` are unresolved.

- [ ] **Step 4: Implement `ObserveFeedUseCase` and `GetPostUseCase`**

```kotlin
package com.blueplanet.app.feed.domain

import com.blueplanet.app.core.model.Post
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

class ObserveFeedUseCase @Inject constructor(
    private val postRepository: PostRepository,
) {
    operator fun invoke(): Flow<List<Post>> = postRepository.observeFeed()
}
```

```kotlin
package com.blueplanet.app.feed.domain

import com.blueplanet.app.core.model.Post
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

class GetPostUseCase @Inject constructor(
    private val postRepository: PostRepository,
) {
    operator fun invoke(postId: String): Flow<Post?> = postRepository.observePost(postId)
}
```

- [ ] **Step 5: Run test to verify it passes**

Run: `./gradlew :app:testDebugUnitTest --tests "com.blueplanet.app.feed.domain.ObserveFeedUseCaseTest"`
Expected: PASS (1 test).

- [ ] **Step 6: Write and pass the `DeletePostUseCase` test**

```kotlin
package com.blueplanet.app.feed.domain

import com.blueplanet.app.core.Result
import com.blueplanet.app.core.model.Post
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakePostRepository : PostRepository {
    var deletedId: String? = null

    override fun observeFeed(): Flow<List<Post>> = flowOf(emptyList())
    override fun observePost(postId: String): Flow<Post?> = flowOf(null)
    override suspend fun createPost(
        title: String,
        description: String,
        imageUrl: String,
        authorUid: String,
        authorName: String,
    ): Result<Unit> = Result.Success(Unit)

    override suspend fun deletePost(postId: String): Result<Unit> {
        deletedId = postId
        return Result.Success(Unit)
    }
}

class DeletePostUseCaseTest {

    @Test
    fun `delegates the post id to the repository`() = runTest {
        val repository = FakePostRepository()
        val useCase = DeletePostUseCase(repository)

        val result = useCase("p1")

        assertTrue(result is Result.Success)
        assertEquals("p1", repository.deletedId)
    }
}
```

```kotlin
package com.blueplanet.app.feed.domain

import com.blueplanet.app.core.Result
import javax.inject.Inject

class DeletePostUseCase @Inject constructor(
    private val postRepository: PostRepository,
) {
    suspend operator fun invoke(postId: String): Result<Unit> = postRepository.deletePost(postId)
}
```

Run: `./gradlew :app:testDebugUnitTest --tests "com.blueplanet.app.feed.domain.DeletePostUseCaseTest"`
Expected: PASS (1 test).

- [ ] **Step 7: Write and pass the `CreatePostUseCase` test**

```kotlin
package com.blueplanet.app.post.domain

import android.net.Uri
import com.blueplanet.app.core.Result
import com.blueplanet.app.core.model.Post
import com.blueplanet.app.feed.domain.PostRepository
import com.blueplanet.app.media.domain.ImageRepository
import com.blueplanet.app.media.domain.UploadImageUseCase
import io.mockk.mockk
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakePostRepository : PostRepository {
    var created: List<Any?>? = null
    override fun observeFeed(): Flow<List<Post>> = flowOf(emptyList())
    override fun observePost(postId: String): Flow<Post?> = flowOf(null)
    override suspend fun createPost(
        title: String,
        description: String,
        imageUrl: String,
        authorUid: String,
        authorName: String,
    ): Result<Unit> {
        created = listOf(title, description, imageUrl, authorUid, authorName)
        return Result.Success(Unit)
    }
    override suspend fun deletePost(postId: String): Result<Unit> = Result.Success(Unit)
}

private class FakeImageRepository : ImageRepository {
    override suspend fun upload(uri: Uri, folder: String): Result<String> =
        Result.Success("https://example.com/uploaded.jpg")
}

class CreatePostUseCaseTest {

    @Test
    fun `uploads the image then creates the post with its download url`() = runTest {
        val postRepository = FakePostRepository()
        val useCase = CreatePostUseCase(postRepository, UploadImageUseCase(FakeImageRepository()))

        val result = useCase(
            title = "Título",
            description = "Descrição",
            imageUri = mockk(relaxed = true),
            authorUid = "u1",
            authorName = "João",
        )

        assertTrue(result is Result.Success)
        assertTrue(postRepository.created == listOf("Título", "Descrição", "https://example.com/uploaded.jpg", "u1", "João"))
    }

    @Test
    fun `blank title fails without uploading`() = runTest {
        val postRepository = FakePostRepository()
        val useCase = CreatePostUseCase(postRepository, UploadImageUseCase(FakeImageRepository()))

        val result = useCase(
            title = "",
            description = "Descrição",
            imageUri = mockk(relaxed = true),
            authorUid = "u1",
            authorName = "João",
        )

        assertTrue(result is Result.Failure)
        assertTrue(postRepository.created == null)
    }
}
```

```kotlin
package com.blueplanet.app.post.domain

import android.net.Uri
import com.blueplanet.app.core.Result
import com.blueplanet.app.feed.domain.PostRepository
import com.blueplanet.app.media.domain.UploadImageUseCase
import javax.inject.Inject

class CreatePostUseCase @Inject constructor(
    private val postRepository: PostRepository,
    private val uploadImageUseCase: UploadImageUseCase,
) {
    suspend operator fun invoke(
        title: String,
        description: String,
        imageUri: Uri,
        authorUid: String,
        authorName: String,
    ): Result<Unit> {
        if (title.isBlank() || description.isBlank()) {
            return Result.Failure(IllegalArgumentException("Preencha todos os campos solicitados!"))
        }
        return when (val uploadResult = uploadImageUseCase(imageUri, folder = "post_images")) {
            is Result.Success -> postRepository.createPost(title, description, uploadResult.data, authorUid, authorName)
            is Result.Failure -> Result.Failure(uploadResult.error)
        }
    }
}
```

Run: `./gradlew :app:testDebugUnitTest --tests "com.blueplanet.app.post.domain.CreatePostUseCaseTest"`
Expected: PASS (2 tests).

- [ ] **Step 8: Implement `FirestorePostRepositoryImpl`**

```kotlin
package com.blueplanet.app.feed.data

import com.blueplanet.app.core.Result
import com.blueplanet.app.core.model.Post
import com.blueplanet.app.feed.domain.PostRepository
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

class FirestorePostRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore,
) : PostRepository {

    private fun postsCollection() = firestore.collection("posts")

    override fun observeFeed(): Flow<List<Post>> = callbackFlow {
        val registration = postsCollection()
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                trySend(snapshot?.documents?.mapNotNull { it.toPost() }.orEmpty())
            }
        awaitClose { registration.remove() }
    }

    override fun observePost(postId: String): Flow<Post?> = callbackFlow {
        val registration = postsCollection().document(postId).addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            trySend(snapshot?.toPost())
        }
        awaitClose { registration.remove() }
    }

    override suspend fun createPost(
        title: String,
        description: String,
        imageUrl: String,
        authorUid: String,
        authorName: String,
    ): Result<Unit> = try {
        val data = mapOf(
            "title" to title,
            "description" to description,
            "imageUrl" to imageUrl,
            "authorUid" to authorUid,
            "authorName" to authorName,
            "createdAt" to FieldValue.serverTimestamp(),
        )
        postsCollection().add(data).await()
        Result.Success(Unit)
    } catch (e: Exception) {
        Result.Failure(e)
    }

    override suspend fun deletePost(postId: String): Result<Unit> = try {
        postsCollection().document(postId).delete().await()
        Result.Success(Unit)
    } catch (e: Exception) {
        Result.Failure(e)
    }

    private fun DocumentSnapshot.toPost(): Post? {
        if (!exists()) return null
        return Post(
            id = id,
            title = getString("title").orEmpty(),
            description = getString("description").orEmpty(),
            imageUrl = getString("imageUrl").orEmpty(),
            authorUid = getString("authorUid").orEmpty(),
            authorName = getString("authorName").orEmpty(),
            createdAtMillis = getTimestamp("createdAt")?.toDate()?.time ?: 0L,
        )
    }
}
```

- [ ] **Step 9: Bind `PostRepository` in `RepositoryModule`**

Modify `app/src/main/java/com/blueplanet/app/di/RepositoryModule.kt`, adding the import and binding alongside the existing three:

```kotlin
import com.blueplanet.app.feed.data.FirestorePostRepositoryImpl
import com.blueplanet.app.feed.domain.PostRepository
```

```kotlin
    @Binds
    @Singleton
    abstract fun bindPostRepository(impl: FirestorePostRepositoryImpl): PostRepository
```

- [ ] **Step 10: Run the full unit test suite**

Run: `./gradlew :app:testDebugUnitTest`
Expected: BUILD SUCCESSFUL, 14 tests passed.

- [ ] **Step 11: Commit**

```bash
git add app/src/main/java/com/blueplanet/app/feed app/src/main/java/com/blueplanet/app/post app/src/main/java/com/blueplanet/app/di/RepositoryModule.kt app/src/test/java/com/blueplanet/app/feed app/src/test/java/com/blueplanet/app/post
git commit -m "feat: add feed and post domain/data layers backed by Firestore"
```

---

### Task 7: Login presentation

**Files:**
- Create: `app/src/main/java/com/blueplanet/app/auth/presentation/LoginViewModel.kt`
- Create: `app/src/main/java/com/blueplanet/app/auth/presentation/LoginScreen.kt`
- Test: `app/src/test/java/com/blueplanet/app/auth/presentation/LoginViewModelTest.kt`
- Test: `app/src/androidTest/java/com/blueplanet/app/auth/presentation/LoginScreenTest.kt`

**Interfaces:**
- Consumes: `LoginUseCase` (Task 4), `UiState` (Task 2), `BluePlanetTheme` (Task 3).
- Produces: `LoginViewModel` (`state: StateFlow<UiState<Unit>>`, `fun login(email: String, password: String)`); `@Composable fun LoginScreen(onLoginSuccess: () -> Unit, onNavigateToRegister: () -> Unit, viewModel: LoginViewModel = hiltViewModel())` — the `onLoginSuccess`/`onNavigateToRegister` callback shape is reused by every later screen (Task 14 wires them to `NavController`).

- [ ] **Step 1: Write the failing `LoginViewModel` test**

```kotlin
package com.blueplanet.app.auth.presentation

import app.cash.turbine.test
import com.blueplanet.app.MainDispatcherRule
import com.blueplanet.app.auth.domain.AuthRepository
import com.blueplanet.app.auth.domain.LoginUseCase
import com.blueplanet.app.core.UiState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private class FakeAuthRepository(private val loginSucceeds: Boolean) : AuthRepository {
    override val currentUserId: String? = null
    override fun observeAuthState(): Flow<Boolean> = flowOf(false)
    override suspend fun login(email: String, password: String) =
        if (loginSucceeds) com.blueplanet.app.core.Result.Success(Unit)
        else com.blueplanet.app.core.Result.Failure(IllegalStateException("Erro ao fazer Login!"))
    override suspend fun register(email: String, password: String) =
        com.blueplanet.app.core.Result.Success("uid")
    override fun logout() = Unit
}

class LoginViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `successful login emits Success`() = runTest {
        val viewModel = LoginViewModel(LoginUseCase(FakeAuthRepository(loginSucceeds = true)))

        viewModel.state.test {
            assertTrue(awaitItem() is UiState.Idle)
            viewModel.login("a@b.com", "123456")
            assertTrue(awaitItem() is UiState.Loading)
            assertTrue(awaitItem() is UiState.Success)
        }
    }

    @Test
    fun `failed login emits Error`() = runTest {
        val viewModel = LoginViewModel(LoginUseCase(FakeAuthRepository(loginSucceeds = false)))

        viewModel.state.test {
            assertTrue(awaitItem() is UiState.Idle)
            viewModel.login("a@b.com", "123456")
            assertTrue(awaitItem() is UiState.Loading)
            assertTrue(awaitItem() is UiState.Error)
        }
    }

    @Test
    fun `blank fields emit Error without a Loading state`() = runTest {
        val viewModel = LoginViewModel(LoginUseCase(FakeAuthRepository(loginSucceeds = true)))

        viewModel.state.test {
            assertTrue(awaitItem() is UiState.Idle)
            viewModel.login("", "")
            assertTrue(awaitItem() is UiState.Error)
        }
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests "com.blueplanet.app.auth.presentation.LoginViewModelTest"`
Expected: FAIL — `LoginViewModel` is unresolved.

- [ ] **Step 3: Implement `LoginViewModel`**

```kotlin
package com.blueplanet.app.auth.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.blueplanet.app.auth.domain.LoginUseCase
import com.blueplanet.app.core.Result
import com.blueplanet.app.core.UiState
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val loginUseCase: LoginUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow<UiState<Unit>>(UiState.Idle)
    val state: StateFlow<UiState<Unit>> = _state.asStateFlow()

    fun login(email: String, password: String) {
        viewModelScope.launch {
            _state.value = UiState.Loading
            when (val result = loginUseCase(email, password)) {
                is Result.Success -> _state.value = UiState.Success(Unit)
                is Result.Failure -> _state.value = UiState.Error(mapError(result.error))
            }
        }
    }

    private fun mapError(error: Throwable): String = when (error) {
        is FirebaseAuthInvalidCredentialsException -> "Email Inválido!"
        is IllegalArgumentException -> error.message ?: "Preencha todos os campos solicitados!"
        else -> "Erro ao fazer Login!"
    }
}
```

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew :app:testDebugUnitTest --tests "com.blueplanet.app.auth.presentation.LoginViewModelTest"`
Expected: PASS (3 tests).

- [ ] **Step 5: Implement `LoginScreen`**

```kotlin
package com.blueplanet.app.auth.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.blueplanet.app.core.UiState

@Composable
fun LoginScreen(
    onLoginSuccess: () -> Unit,
    onNavigateToRegister: () -> Unit,
    viewModel: LoginViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    LaunchedEffect(state) {
        if (state is UiState.Success) onLoginSuccess()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(text = "BluePlanet", style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(32.dp))

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email") },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Senha") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(24.dp))

        if (state is UiState.Error) {
            Text(
                text = (state as UiState.Error).message,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag("login_error_message"),
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

        if (state is UiState.Loading) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
        } else {
            Button(
                onClick = { viewModel.login(email, password) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Entrar")
            }
        }

        TextButton(onClick = onNavigateToRegister) {
            Text("Criar conta")
        }
    }
}
```

- [ ] **Step 6: Write the Compose UI test for empty-field validation**

```kotlin
package com.blueplanet.app.auth.presentation

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsDisplayed
import com.blueplanet.app.auth.domain.AuthRepository
import com.blueplanet.app.auth.domain.LoginUseCase
import com.blueplanet.app.core.Result
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test

private class FakeAuthRepository : AuthRepository {
    override val currentUserId: String? = null
    override fun observeAuthState(): Flow<Boolean> = flowOf(false)
    override suspend fun login(email: String, password: String) = Result.Success(Unit)
    override suspend fun register(email: String, password: String) = Result.Success("uid")
    override fun logout() = Unit
}

class LoginScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `submitting with empty fields shows the validation message`() {
        composeTestRule.setContent {
            LoginScreen(
                onLoginSuccess = {},
                onNavigateToRegister = {},
                viewModel = LoginViewModel(LoginUseCase(FakeAuthRepository())),
            )
        }

        composeTestRule.onNodeWithText("Entrar").performClick()

        composeTestRule.onNodeWithTag("login_error_message").assertIsDisplayed()
    }
}
```

- [ ] **Step 7: Run the Compose UI test (requires a connected device/emulator — run in Android Studio on Windows)**

Run: `./gradlew :app:connectedDebugAndroidTest --tests "com.blueplanet.app.auth.presentation.LoginScreenTest"`
Expected: PASS (1 test). This step needs a running emulator/device — if none is attached in this environment, run it from Android Studio's test runner instead and confirm the same result.

- [ ] **Step 8: Run the unit test suite**

Run: `./gradlew :app:testDebugUnitTest`
Expected: BUILD SUCCESSFUL, 17 tests passed.

- [ ] **Step 9: Commit**

```bash
git add app/src/main/java/com/blueplanet/app/auth/presentation app/src/test/java/com/blueplanet/app/auth/presentation app/src/androidTest/java/com/blueplanet/app/auth/presentation
git commit -m "feat: add Login screen with validation and Firebase error mapping"
```

---

### Task 8: Register presentation

**Files:**
- Create: `app/src/main/java/com/blueplanet/app/auth/presentation/RegisterViewModel.kt`
- Create: `app/src/main/java/com/blueplanet/app/auth/presentation/RegisterScreen.kt`
- Test: `app/src/test/java/com/blueplanet/app/auth/presentation/RegisterViewModelTest.kt`

**Interfaces:**
- Consumes: `RegisterUseCase` (Task 4), `UiState` (Task 2).
- Produces: `RegisterViewModel` (`state: StateFlow<UiState<Unit>>`, `fun register(name: String, email: String, password: String)`); `@Composable fun RegisterScreen(onRegisterSuccess: () -> Unit, viewModel: RegisterViewModel = hiltViewModel())`.

- [ ] **Step 1: Write the failing `RegisterViewModel` test**

```kotlin
package com.blueplanet.app.auth.presentation

import app.cash.turbine.test
import com.blueplanet.app.MainDispatcherRule
import com.blueplanet.app.auth.domain.AuthRepository
import com.blueplanet.app.auth.domain.RegisterUseCase
import com.blueplanet.app.core.Result
import com.blueplanet.app.core.UiState
import com.blueplanet.app.core.model.User
import com.blueplanet.app.user.domain.UserRepository
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private class FakeAuthRepository(private val registerResult: Result<String>) : AuthRepository {
    override val currentUserId: String? = null
    override fun observeAuthState(): Flow<Boolean> = flowOf(false)
    override suspend fun login(email: String, password: String) = Result.Success(Unit)
    override suspend fun register(email: String, password: String) = registerResult
    override fun logout() = Unit
}

private class FakeUserRepository : UserRepository {
    override fun observeUser(uid: String): Flow<User> = flowOf(User(uid, "", null))
    override suspend fun createProfile(uid: String, name: String) = Result.Success(Unit)
    override suspend fun updateProfile(uid: String, name: String, photoUrl: String?) = Result.Success(Unit)
}

class RegisterViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `successful registration emits Success`() = runTest {
        val useCase = RegisterUseCase(FakeAuthRepository(Result.Success("uid")), FakeUserRepository())
        val viewModel = RegisterViewModel(useCase)

        viewModel.state.test {
            assertTrue(awaitItem() is UiState.Idle)
            viewModel.register("João", "a@b.com", "123456")
            assertTrue(awaitItem() is UiState.Loading)
            assertTrue(awaitItem() is UiState.Success)
        }
    }

    @Test
    fun `weak password maps to a friendly pt-BR message`() = runTest {
        val useCase = RegisterUseCase(
            FakeAuthRepository(Result.Failure(FirebaseAuthWeakPasswordException("reason", "msg", "weak"))),
            FakeUserRepository(),
        )
        val viewModel = RegisterViewModel(useCase)

        viewModel.state.test {
            assertTrue(awaitItem() is UiState.Idle)
            viewModel.register("João", "a@b.com", "123")
            assertTrue(awaitItem() is UiState.Loading)
            val error = awaitItem() as UiState.Error
            assertTrue(error.message == "Digite uma senha com no mínimo 6 caracteres!")
        }
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests "com.blueplanet.app.auth.presentation.RegisterViewModelTest"`
Expected: FAIL — `RegisterViewModel` is unresolved.

- [ ] **Step 3: Implement `RegisterViewModel`**

```kotlin
package com.blueplanet.app.auth.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.blueplanet.app.auth.domain.RegisterUseCase
import com.blueplanet.app.core.Result
import com.blueplanet.app.core.UiState
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RegisterViewModel @Inject constructor(
    private val registerUseCase: RegisterUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow<UiState<Unit>>(UiState.Idle)
    val state: StateFlow<UiState<Unit>> = _state.asStateFlow()

    fun register(name: String, email: String, password: String) {
        viewModelScope.launch {
            _state.value = UiState.Loading
            when (val result = registerUseCase(name, email, password)) {
                is Result.Success -> _state.value = UiState.Success(Unit)
                is Result.Failure -> _state.value = UiState.Error(mapError(result.error))
            }
        }
    }

    private fun mapError(error: Throwable): String = when (error) {
        is FirebaseAuthWeakPasswordException -> "Digite uma senha com no mínimo 6 caracteres!"
        is FirebaseAuthUserCollisionException -> "Email já utilizado, Utilize outro Email!"
        is FirebaseAuthInvalidCredentialsException -> "Email Inválido!"
        is IllegalArgumentException -> error.message ?: "Preencha todos os campos solicitados!"
        else -> "Erro ao cadastrar Usuário!"
    }
}
```

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew :app:testDebugUnitTest --tests "com.blueplanet.app.auth.presentation.RegisterViewModelTest"`
Expected: PASS (2 tests).

- [ ] **Step 5: Implement `RegisterScreen`**

```kotlin
package com.blueplanet.app.auth.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.blueplanet.app.core.UiState

@Composable
fun RegisterScreen(
    onRegisterSuccess: () -> Unit,
    viewModel: RegisterViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    LaunchedEffect(state) {
        if (state is UiState.Success) onRegisterSuccess()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(text = "Criar conta", style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(32.dp))

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Nome") },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email") },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Senha") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(24.dp))

        if (state is UiState.Error) {
            Text(
                text = (state as UiState.Error).message,
                color = MaterialTheme.colorScheme.error,
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

        if (state is UiState.Loading) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
        } else {
            Button(
                onClick = { viewModel.register(name, email, password) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Cadastrar")
            }
        }
    }
}
```

- [ ] **Step 6: Run the unit test suite**

Run: `./gradlew :app:testDebugUnitTest`
Expected: BUILD SUCCESSFUL, 19 tests passed.

- [ ] **Step 7: Commit**

```bash
git add app/src/main/java/com/blueplanet/app/auth/presentation app/src/test/java/com/blueplanet/app/auth/presentation
git commit -m "feat: add Register screen with Firebase error mapping"
```

### Task 9: Home (feed list) presentation

**Files:**
- Create: `app/src/main/java/com/blueplanet/app/feed/presentation/HomeViewModel.kt`
- Create: `app/src/main/java/com/blueplanet/app/feed/presentation/HomeScreen.kt`
- Test: `app/src/test/java/com/blueplanet/app/feed/presentation/HomeViewModelTest.kt`

**Interfaces:**
- Consumes: `ObserveFeedUseCase` (Task 6), `UiState`/`Post` (Task 2).
- Produces: `HomeViewModel` (`state: StateFlow<UiState<List<Post>>>`); `@Composable fun HomeScreen(onPostClick: (String) -> Unit, onAddPostClick: () -> Unit, onProfileClick: () -> Unit, viewModel: HomeViewModel = hiltViewModel())`.

- [ ] **Step 1: Write the failing `HomeViewModel` test**

```kotlin
package com.blueplanet.app.feed.presentation

import app.cash.turbine.test
import com.blueplanet.app.MainDispatcherRule
import com.blueplanet.app.core.UiState
import com.blueplanet.app.core.model.Post
import com.blueplanet.app.feed.domain.ObserveFeedUseCase
import com.blueplanet.app.feed.domain.PostRepository
import com.blueplanet.app.core.Result
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private val samplePost = Post("p1", "T", "D", "https://x/i.jpg", "u1", "João", 0L)

private class FakePostRepository(private val feed: List<Post>) : PostRepository {
    override fun observeFeed(): Flow<List<Post>> = flowOf(feed)
    override fun observePost(postId: String): Flow<Post?> = flowOf(null)
    override suspend fun createPost(title: String, description: String, imageUrl: String, authorUid: String, authorName: String) = Result.Success(Unit)
    override suspend fun deletePost(postId: String) = Result.Success(Unit)
}

class HomeViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `emits Success with the feed once collected`() = runTest {
        val viewModel = HomeViewModel(ObserveFeedUseCase(FakePostRepository(listOf(samplePost))))

        viewModel.state.test {
            assertTrue(awaitItem() is UiState.Loading)
            val success = awaitItem() as UiState.Success
            assertEquals(listOf(samplePost), success.data)
        }
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests "com.blueplanet.app.feed.presentation.HomeViewModelTest"`
Expected: FAIL — `HomeViewModel` is unresolved.

- [ ] **Step 3: Implement `HomeViewModel`**

```kotlin
package com.blueplanet.app.feed.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.blueplanet.app.core.UiState
import com.blueplanet.app.core.model.Post
import com.blueplanet.app.feed.domain.ObserveFeedUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    observeFeedUseCase: ObserveFeedUseCase,
) : ViewModel() {

    val state: StateFlow<UiState<List<Post>>> = observeFeedUseCase()
        .map<List<Post>, UiState<List<Post>>> { UiState.Success(it) }
        .catch { emit(UiState.Error(it.message ?: "Erro ao carregar o feed!")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Loading)
}
```

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew :app:testDebugUnitTest --tests "com.blueplanet.app.feed.presentation.HomeViewModelTest"`
Expected: PASS (1 test).

- [ ] **Step 5: Implement `HomeScreen`**

```kotlin
package com.blueplanet.app.feed.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Card
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.blueplanet.app.core.UiState
import com.blueplanet.app.core.model.Post

@Composable
fun HomeScreen(
    onPostClick: (String) -> Unit,
    onAddPostClick: () -> Unit,
    onProfileClick: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("BluePlanet") },
                actions = {
                    IconButton(onClick = onProfileClick) {
                        Icon(Icons.Filled.Person, contentDescription = "Perfil")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddPostClick) {
                Icon(Icons.Filled.Add, contentDescription = "Novo post")
            }
        },
    ) { padding ->
        when (state) {
            is UiState.Loading -> Box(Modifier.fillMaxSize().padding(padding)) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            }
            is UiState.Error -> Box(Modifier.fillMaxSize().padding(padding)) {
                Text(
                    text = (state as UiState.Error).message,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            is UiState.Success -> {
                val posts = (state as UiState.Success<List<Post>>).data
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    modifier = Modifier.fillMaxSize().padding(padding),
                ) {
                    items(posts, key = { it.id }) { post ->
                        PostCard(post = post, onClick = { onPostClick(post.id) })
                    }
                }
            }
            is UiState.Idle -> Unit
        }
    }
}

@Composable
private fun PostCard(post: Post, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        onClick = onClick,
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            AsyncImage(
                model = post.imageUrl,
                contentDescription = post.title,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .padding(bottom = 8.dp),
            )
            Text(text = post.title, style = MaterialTheme.typography.titleLarge)
            Text(text = post.authorName, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
```

- [ ] **Step 6: Run the unit test suite**

Run: `./gradlew :app:testDebugUnitTest`
Expected: BUILD SUCCESSFUL, 20 tests passed.

- [ ] **Step 7: Commit**

```bash
git add app/src/main/java/com/blueplanet/app/feed/presentation app/src/test/java/com/blueplanet/app/feed/presentation
git commit -m "feat: add Home feed screen with Coil image loading"
```

---

### Task 10: Post detail presentation

**Files:**
- Create: `app/src/main/java/com/blueplanet/app/feed/presentation/PostDetailViewModel.kt`
- Create: `app/src/main/java/com/blueplanet/app/feed/presentation/PostDetailScreen.kt`
- Test: `app/src/test/java/com/blueplanet/app/feed/presentation/PostDetailViewModelTest.kt`

**Interfaces:**
- Consumes: `GetPostUseCase`, `DeletePostUseCase` (Task 6), `AuthRepository` (Task 4), `UiState`/`Post` (Task 2).
- Produces: `PostDetailViewModel` (`state: StateFlow<UiState<Post>>`, `deleteState: StateFlow<UiState<Unit>>`, `val currentUserId: String?`, `fun deletePost()`); `@Composable fun PostDetailScreen(onDeleted: () -> Unit, viewModel: PostDetailViewModel = hiltViewModel())`. Reads the `postId` nav argument via `SavedStateHandle["postId"]`, which Task 14's `NavHost` route must supply under that exact key.

- [ ] **Step 1: Write the failing `PostDetailViewModel` test**

```kotlin
package com.blueplanet.app.feed.presentation

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.blueplanet.app.MainDispatcherRule
import com.blueplanet.app.auth.domain.AuthRepository
import com.blueplanet.app.core.Result
import com.blueplanet.app.core.UiState
import com.blueplanet.app.core.model.Post
import com.blueplanet.app.feed.domain.DeletePostUseCase
import com.blueplanet.app.feed.domain.GetPostUseCase
import com.blueplanet.app.feed.domain.PostRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private val samplePost = Post("p1", "T", "D", "https://x/i.jpg", "owner-uid", "João", 0L)

private class FakePostRepository : PostRepository {
    var deletedId: String? = null
    override fun observeFeed(): Flow<List<Post>> = flowOf(emptyList())
    override fun observePost(postId: String): Flow<Post?> = flowOf(samplePost.takeIf { it.id == postId })
    override suspend fun createPost(title: String, description: String, imageUrl: String, authorUid: String, authorName: String) = Result.Success(Unit)
    override suspend fun deletePost(postId: String): Result<Unit> {
        deletedId = postId
        return Result.Success(Unit)
    }
}

private class FakeAuthRepository(override val currentUserId: String?) : AuthRepository {
    override fun observeAuthState(): Flow<Boolean> = flowOf(currentUserId != null)
    override suspend fun login(email: String, password: String) = Result.Success(Unit)
    override suspend fun register(email: String, password: String) = Result.Success("uid")
    override fun logout() = Unit
}

class PostDetailViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `loads the post matching the postId argument`() = runTest {
        val repository = FakePostRepository()
        val viewModel = PostDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf("postId" to "p1")),
            getPostUseCase = GetPostUseCase(repository),
            deletePostUseCase = DeletePostUseCase(repository),
            authRepository = FakeAuthRepository(currentUserId = "owner-uid"),
        )

        viewModel.state.test {
            assertTrue(awaitItem() is UiState.Loading)
            val success = awaitItem() as UiState.Success
            assertEquals(samplePost, success.data)
        }
        assertEquals("owner-uid", viewModel.currentUserId)
    }

    @Test
    fun `deletePost delegates the postId to the use case`() = runTest {
        val repository = FakePostRepository()
        val viewModel = PostDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf("postId" to "p1")),
            getPostUseCase = GetPostUseCase(repository),
            deletePostUseCase = DeletePostUseCase(repository),
            authRepository = FakeAuthRepository(currentUserId = "owner-uid"),
        )

        viewModel.deleteState.test {
            assertTrue(awaitItem() is UiState.Idle)
            viewModel.deletePost()
            assertTrue(awaitItem() is UiState.Loading)
            assertTrue(awaitItem() is UiState.Success)
        }
        assertEquals("p1", repository.deletedId)
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests "com.blueplanet.app.feed.presentation.PostDetailViewModelTest"`
Expected: FAIL — `PostDetailViewModel` is unresolved.

- [ ] **Step 3: Implement `PostDetailViewModel`**

```kotlin
package com.blueplanet.app.feed.presentation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.blueplanet.app.auth.domain.AuthRepository
import com.blueplanet.app.core.Result
import com.blueplanet.app.core.UiState
import com.blueplanet.app.core.model.Post
import com.blueplanet.app.feed.domain.DeletePostUseCase
import com.blueplanet.app.feed.domain.GetPostUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PostDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    getPostUseCase: GetPostUseCase,
    private val deletePostUseCase: DeletePostUseCase,
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val postId: String = checkNotNull(savedStateHandle["postId"])
    val currentUserId: String? get() = authRepository.currentUserId

    val state: StateFlow<UiState<Post>> = getPostUseCase(postId)
        .map<Post?, UiState<Post>> { post ->
            if (post != null) UiState.Success(post) else UiState.Error("Post não encontrado")
        }
        .catch { emit(UiState.Error(it.message ?: "Erro ao carregar o post!")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Loading)

    private val _deleteState = MutableStateFlow<UiState<Unit>>(UiState.Idle)
    val deleteState: StateFlow<UiState<Unit>> = _deleteState.asStateFlow()

    fun deletePost() {
        viewModelScope.launch {
            _deleteState.value = UiState.Loading
            when (val result = deletePostUseCase(postId)) {
                is Result.Success -> _deleteState.value = UiState.Success(Unit)
                is Result.Failure -> _deleteState.value = UiState.Error(result.error.message ?: "Erro ao deletar o post!")
            }
        }
    }
}
```

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew :app:testDebugUnitTest --tests "com.blueplanet.app.feed.presentation.PostDetailViewModelTest"`
Expected: PASS (2 tests).

- [ ] **Step 5: Implement `PostDetailScreen`**

```kotlin
package com.blueplanet.app.feed.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.blueplanet.app.core.UiState
import com.blueplanet.app.core.model.Post

@Composable
fun PostDetailScreen(
    onDeleted: () -> Unit,
    viewModel: PostDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val deleteState by viewModel.deleteState.collectAsStateWithLifecycle()

    LaunchedEffect(deleteState) {
        if (deleteState is UiState.Success) onDeleted()
    }

    Scaffold(topBar = { TopAppBar(title = { Text("Post") }) }) { padding ->
        when (state) {
            is UiState.Success -> {
                val post = (state as UiState.Success<Post>).data
                Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
                    AsyncImage(
                        model = post.imageUrl,
                        contentDescription = post.title,
                        modifier = Modifier.fillMaxWidth().height(240.dp),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(text = post.title, style = MaterialTheme.typography.titleLarge)
                    Text(text = post.description, style = MaterialTheme.typography.bodyLarge)
                    Text(text = "por ${post.authorName}", style = MaterialTheme.typography.bodyMedium)
                    if (viewModel.currentUserId == post.authorUid) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(onClick = { viewModel.deletePost() }) {
                            Text("Deletar post")
                        }
                    }
                }
            }
            is UiState.Error -> Text(
                text = (state as UiState.Error).message,
                modifier = Modifier.padding(padding).padding(16.dp),
            )
            else -> Unit
        }
    }
}
```

- [ ] **Step 6: Run the unit test suite**

Run: `./gradlew :app:testDebugUnitTest`
Expected: BUILD SUCCESSFUL, 22 tests passed.

- [ ] **Step 7: Commit**

```bash
git add app/src/main/java/com/blueplanet/app/feed/presentation app/src/test/java/com/blueplanet/app/feed/presentation
git commit -m "feat: add Post detail screen with owner-only delete"
```

---

### Task 11: Add post presentation

**Files:**
- Create: `app/src/main/java/com/blueplanet/app/post/presentation/AddPostViewModel.kt`
- Create: `app/src/main/java/com/blueplanet/app/post/presentation/AddPostScreen.kt`
- Test: `app/src/test/java/com/blueplanet/app/post/presentation/AddPostViewModelTest.kt`

**Interfaces:**
- Consumes: `CreatePostUseCase` (Task 6), `AuthRepository` (Task 4), `ObserveUserProfileUseCase` (Task 4), `UiState` (Task 2).
- Produces: `AddPostViewModel` (`state: StateFlow<UiState<Unit>>`, `fun createPost(title: String, description: String, imageUri: Uri?)`); `@Composable fun AddPostScreen(onPostCreated: () -> Unit, viewModel: AddPostViewModel = hiltViewModel())`.

- [ ] **Step 1: Write the failing `AddPostViewModel` test**

```kotlin
package com.blueplanet.app.post.presentation

import android.net.Uri
import app.cash.turbine.test
import com.blueplanet.app.MainDispatcherRule
import com.blueplanet.app.auth.domain.AuthRepository
import com.blueplanet.app.core.Result
import com.blueplanet.app.core.UiState
import com.blueplanet.app.core.model.Post
import com.blueplanet.app.core.model.User
import com.blueplanet.app.feed.domain.PostRepository
import com.blueplanet.app.media.domain.ImageRepository
import com.blueplanet.app.media.domain.UploadImageUseCase
import com.blueplanet.app.post.domain.CreatePostUseCase
import com.blueplanet.app.user.domain.ObserveUserProfileUseCase
import com.blueplanet.app.user.domain.UserRepository
import io.mockk.mockk
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private class FakePostRepository : PostRepository {
    var created: String? = null
    override fun observeFeed(): Flow<List<Post>> = flowOf(emptyList())
    override fun observePost(postId: String): Flow<Post?> = flowOf(null)
    override suspend fun createPost(title: String, description: String, imageUrl: String, authorUid: String, authorName: String): Result<Unit> {
        created = title
        return Result.Success(Unit)
    }
    override suspend fun deletePost(postId: String) = Result.Success(Unit)
}

private class FakeImageRepository : ImageRepository {
    override suspend fun upload(uri: Uri, folder: String) = Result.Success("https://x/i.jpg")
}

private class FakeAuthRepository : AuthRepository {
    override val currentUserId: String = "u1"
    override fun observeAuthState(): Flow<Boolean> = flowOf(true)
    override suspend fun login(email: String, password: String) = Result.Success(Unit)
    override suspend fun register(email: String, password: String) = Result.Success("u1")
    override fun logout() = Unit
}

private class FakeUserRepository : UserRepository {
    override fun observeUser(uid: String): Flow<User> = flowOf(User(uid, "João", null))
    override suspend fun createProfile(uid: String, name: String) = Result.Success(Unit)
    override suspend fun updateProfile(uid: String, name: String, photoUrl: String?) = Result.Success(Unit)
}

class AddPostViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun buildViewModel(postRepository: FakePostRepository) = AddPostViewModel(
        createPostUseCase = CreatePostUseCase(postRepository, UploadImageUseCase(FakeImageRepository())),
        authRepository = FakeAuthRepository(),
        observeUserProfileUseCase = ObserveUserProfileUseCase(FakeUserRepository()),
    )

    @Test
    fun `creates the post using the current user's uid and name`() = runTest {
        val postRepository = FakePostRepository()
        val viewModel = buildViewModel(postRepository)

        viewModel.state.test {
            assertTrue(awaitItem() is UiState.Idle)
            viewModel.createPost("Título", "Descrição", mockk<Uri>(relaxed = true))
            assertTrue(awaitItem() is UiState.Loading)
            assertTrue(awaitItem() is UiState.Success)
        }
        assertTrue(postRepository.created == "Título")
    }

    @Test
    fun `missing image emits Error without touching the repository`() = runTest {
        val postRepository = FakePostRepository()
        val viewModel = buildViewModel(postRepository)

        viewModel.state.test {
            assertTrue(awaitItem() is UiState.Idle)
            viewModel.createPost("Título", "Descrição", imageUri = null)
            assertTrue(awaitItem() is UiState.Error)
        }
        assertTrue(postRepository.created == null)
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests "com.blueplanet.app.post.presentation.AddPostViewModelTest"`
Expected: FAIL — `AddPostViewModel` is unresolved.

- [ ] **Step 3: Implement `AddPostViewModel`**

```kotlin
package com.blueplanet.app.post.presentation

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.blueplanet.app.auth.domain.AuthRepository
import com.blueplanet.app.core.Result
import com.blueplanet.app.core.UiState
import com.blueplanet.app.post.domain.CreatePostUseCase
import com.blueplanet.app.user.domain.ObserveUserProfileUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AddPostViewModel @Inject constructor(
    private val createPostUseCase: CreatePostUseCase,
    private val authRepository: AuthRepository,
    private val observeUserProfileUseCase: ObserveUserProfileUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow<UiState<Unit>>(UiState.Idle)
    val state: StateFlow<UiState<Unit>> = _state.asStateFlow()

    fun createPost(title: String, description: String, imageUri: Uri?) {
        val uid = authRepository.currentUserId
        if (imageUri == null || uid == null) {
            _state.value = UiState.Error("Selecione uma imagem antes de publicar!")
            return
        }
        viewModelScope.launch {
            _state.value = UiState.Loading
            val user = observeUserProfileUseCase(uid).first()
            when (val result = createPostUseCase(title, description, imageUri, uid, user.name)) {
                is Result.Success -> _state.value = UiState.Success(Unit)
                is Result.Failure -> _state.value = UiState.Error(result.error.message ?: "Erro ao publicar o post!")
            }
        }
    }
}
```

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew :app:testDebugUnitTest --tests "com.blueplanet.app.post.presentation.AddPostViewModelTest"`
Expected: PASS (2 tests).

- [ ] **Step 5: Implement `AddPostScreen`**

```kotlin
package com.blueplanet.app.post.presentation

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.blueplanet.app.core.UiState

@Composable
fun AddPostScreen(
    onPostCreated: () -> Unit,
    viewModel: AddPostViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var imageUri by remember { mutableStateOf<Uri?>(null) }

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        imageUri = uri
    }

    LaunchedEffect(state) {
        if (state is UiState.Success) onPostCreated()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(text = "Novo post", style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(16.dp))

        OutlinedButton(onClick = { pickImage.launch("image/*") }, modifier = Modifier.fillMaxWidth()) {
            Text("Escolher imagem")
        }
        imageUri?.let {
            Spacer(modifier = Modifier.height(12.dp))
            AsyncImage(model = it, contentDescription = null, modifier = Modifier.fillMaxWidth())
        }
        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Título") },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("Descrição") },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(24.dp))

        if (state is UiState.Error) {
            Text(
                text = (state as UiState.Error).message,
                color = MaterialTheme.colorScheme.error,
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

        if (state is UiState.Loading) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
        } else {
            Button(
                onClick = { viewModel.createPost(title, description, imageUri) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Publicar")
            }
        }
    }
}
```

- [ ] **Step 6: Run the unit test suite**

Run: `./gradlew :app:testDebugUnitTest`
Expected: BUILD SUCCESSFUL, 24 tests passed.

- [ ] **Step 7: Commit**

```bash
git add app/src/main/java/com/blueplanet/app/post/presentation app/src/test/java/com/blueplanet/app/post/presentation
git commit -m "feat: add Add Post screen with image picker"
```

### Task 12: Profile presentation

**Files:**
- Create: `app/src/main/java/com/blueplanet/app/profile/presentation/ProfileViewModel.kt`
- Create: `app/src/main/java/com/blueplanet/app/profile/presentation/ProfileScreen.kt`
- Test: `app/src/test/java/com/blueplanet/app/profile/presentation/ProfileViewModelTest.kt`

**Interfaces:**
- Consumes: `AuthRepository`/`LogoutUseCase` (Task 4), `ObserveUserProfileUseCase`/`UpdateUserProfileUseCase` (Task 4), `UploadImageUseCase` (Task 5), `UiState`/`User` (Task 2).
- Produces: `ProfileViewModel` (`state: StateFlow<UiState<User>>`, `updateState: StateFlow<UiState<Unit>>`, `fun updatePhoto(uri: Uri)`, `fun logout()`); `@Composable fun ProfileScreen(onLogout: () -> Unit, viewModel: ProfileViewModel = hiltViewModel())`.

- [ ] **Step 1: Write the failing `ProfileViewModel` test**

```kotlin
package com.blueplanet.app.profile.presentation

import android.net.Uri
import app.cash.turbine.test
import com.blueplanet.app.MainDispatcherRule
import com.blueplanet.app.auth.domain.AuthRepository
import com.blueplanet.app.auth.domain.LogoutUseCase
import com.blueplanet.app.core.Result
import com.blueplanet.app.core.UiState
import com.blueplanet.app.core.model.User
import com.blueplanet.app.media.domain.ImageRepository
import com.blueplanet.app.media.domain.UploadImageUseCase
import com.blueplanet.app.user.domain.ObserveUserProfileUseCase
import com.blueplanet.app.user.domain.UpdateUserProfileUseCase
import com.blueplanet.app.user.domain.UserRepository
import io.mockk.mockk
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private class FakeAuthRepository : AuthRepository {
    override val currentUserId: String = "u1"
    var loggedOut = false
    override fun observeAuthState(): Flow<Boolean> = flowOf(true)
    override suspend fun login(email: String, password: String) = Result.Success(Unit)
    override suspend fun register(email: String, password: String) = Result.Success("u1")
    override fun logout() { loggedOut = true }
}

private class FakeUserRepository : UserRepository {
    val userFlow = MutableStateFlow(User("u1", "João", null))
    var updatedPhotoUrl: String? = null

    override fun observeUser(uid: String): Flow<User> = userFlow
    override suspend fun createProfile(uid: String, name: String) = Result.Success(Unit)
    override suspend fun updateProfile(uid: String, name: String, photoUrl: String?): Result<Unit> {
        updatedPhotoUrl = photoUrl
        userFlow.value = userFlow.value.copy(photoUrl = photoUrl)
        return Result.Success(Unit)
    }
}

private class FakeImageRepository : ImageRepository {
    override suspend fun upload(uri: Uri, folder: String) = Result.Success("https://x/photo.jpg")
}

class ProfileViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun buildViewModel(userRepository: FakeUserRepository, authRepository: FakeAuthRepository) = ProfileViewModel(
        authRepository = authRepository,
        observeUserProfileUseCase = ObserveUserProfileUseCase(userRepository),
        updateUserProfileUseCase = UpdateUserProfileUseCase(userRepository),
        uploadImageUseCase = UploadImageUseCase(FakeImageRepository()),
        logoutUseCase = LogoutUseCase(authRepository),
    )

    @Test
    fun `loads the current user's profile`() = runTest {
        val viewModel = buildViewModel(FakeUserRepository(), FakeAuthRepository())

        viewModel.state.test {
            assertTrue(awaitItem() is UiState.Loading)
            val success = awaitItem() as UiState.Success
            assertEquals("João", success.data.name)
        }
    }

    @Test
    fun `updatePhoto uploads then persists the new photo url`() = runTest {
        val userRepository = FakeUserRepository()
        val viewModel = buildViewModel(userRepository, FakeAuthRepository())
        viewModel.state.test { awaitItem(); awaitItem() }

        viewModel.updateState.test {
            assertTrue(awaitItem() is UiState.Idle)
            viewModel.updatePhoto(mockk(relaxed = true))
            assertTrue(awaitItem() is UiState.Loading)
            assertTrue(awaitItem() is UiState.Success)
        }
        assertEquals("https://x/photo.jpg", userRepository.updatedPhotoUrl)
    }

    @Test
    fun `logout delegates to the auth repository`() {
        val authRepository = FakeAuthRepository()
        val viewModel = buildViewModel(FakeUserRepository(), authRepository)

        viewModel.logout()

        assertTrue(authRepository.loggedOut)
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests "com.blueplanet.app.profile.presentation.ProfileViewModelTest"`
Expected: FAIL — `ProfileViewModel` is unresolved.

- [ ] **Step 3: Implement `ProfileViewModel`**

```kotlin
package com.blueplanet.app.profile.presentation

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.blueplanet.app.auth.domain.AuthRepository
import com.blueplanet.app.auth.domain.LogoutUseCase
import com.blueplanet.app.core.Result
import com.blueplanet.app.core.UiState
import com.blueplanet.app.core.model.User
import com.blueplanet.app.media.domain.UploadImageUseCase
import com.blueplanet.app.user.domain.ObserveUserProfileUseCase
import com.blueplanet.app.user.domain.UpdateUserProfileUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    observeUserProfileUseCase: ObserveUserProfileUseCase,
    private val updateUserProfileUseCase: UpdateUserProfileUseCase,
    private val uploadImageUseCase: UploadImageUseCase,
    private val logoutUseCase: LogoutUseCase,
) : ViewModel() {

    private val uid: String = checkNotNull(authRepository.currentUserId)

    val state: StateFlow<UiState<User>> = observeUserProfileUseCase(uid)
        .map<User, UiState<User>> { UiState.Success(it) }
        .catch { emit(UiState.Error(it.message ?: "Erro ao carregar o perfil!")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Loading)

    private val _updateState = MutableStateFlow<UiState<Unit>>(UiState.Idle)
    val updateState: StateFlow<UiState<Unit>> = _updateState.asStateFlow()

    fun updatePhoto(uri: Uri) {
        viewModelScope.launch {
            _updateState.value = UiState.Loading
            val currentName = (state.value as? UiState.Success)?.data?.name.orEmpty()
            when (val uploadResult = uploadImageUseCase(uri, folder = "profile_photos")) {
                is Result.Success -> {
                    val updateResult = updateUserProfileUseCase(uid, currentName, uploadResult.data)
                    _updateState.value = if (updateResult is Result.Success) {
                        UiState.Success(Unit)
                    } else {
                        UiState.Error((updateResult as Result.Failure).error.message ?: "Erro ao atualizar a foto!")
                    }
                }
                is Result.Failure -> _updateState.value = UiState.Error(uploadResult.error.message ?: "Erro ao enviar a imagem!")
            }
        }
    }

    fun logout() = logoutUseCase()
}
```

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew :app:testDebugUnitTest --tests "com.blueplanet.app.profile.presentation.ProfileViewModelTest"`
Expected: PASS (3 tests).

- [ ] **Step 5: Implement `ProfileScreen`**

```kotlin
package com.blueplanet.app.profile.presentation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.blueplanet.app.core.UiState
import com.blueplanet.app.core.model.User

@Composable
fun ProfileScreen(
    onLogout: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) viewModel.updatePhoto(uri)
    }

    var loggedOut by remember { mutableStateOf(false) }
    LaunchedEffect(loggedOut) {
        if (loggedOut) onLogout()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        when (state) {
            is UiState.Success -> {
                val user = (state as UiState.Success<User>).data
                AsyncImage(
                    model = user.photoUrl,
                    contentDescription = "Foto de perfil",
                    modifier = Modifier
                        .size(96.dp)
                        .clip(CircleShape)
                        .align(Alignment.CenterHorizontally),
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = user.name,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }
            is UiState.Error -> Text(
                text = (state as UiState.Error).message,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            else -> Unit
        }

        Spacer(modifier = Modifier.height(24.dp))
        OutlinedButton(onClick = { pickImage.launch("image/*") }, modifier = Modifier.fillMaxWidth()) {
            Text("Trocar foto")
        }
        if (updateState is UiState.Error) {
            Text(
                text = (updateState as UiState.Error).message,
                color = MaterialTheme.colorScheme.error,
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = {
                viewModel.logout()
                loggedOut = true
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Sair")
        }
    }
}
```

- [ ] **Step 6: Run the unit test suite**

Run: `./gradlew :app:testDebugUnitTest`
Expected: BUILD SUCCESSFUL, 27 tests passed.

- [ ] **Step 7: Commit**

```bash
git add app/src/main/java/com/blueplanet/app/profile app/src/test/java/com/blueplanet/app/profile
git commit -m "feat: add Profile screen with photo upload and logout"
```

### Task 13: Splash presentation — the rotating planet animation

**Files:**
- Create: `app/src/main/java/com/blueplanet/app/splash/presentation/SplashViewModel.kt`
- Create: `app/src/main/java/com/blueplanet/app/splash/presentation/SplashScreen.kt`
- Test: `app/src/test/java/com/blueplanet/app/splash/presentation/SplashViewModelTest.kt`

**Interfaces:**
- Consumes: `ObserveAuthStateUseCase` (Task 4), theme colors (Task 3).
- Produces: `SplashViewModel` (`isLoggedIn: StateFlow<Boolean?>`, `null` = auth state not yet known); `@Composable fun SplashScreen(onNavigateToHome: () -> Unit, onNavigateToLogin: () -> Unit, viewModel: SplashViewModel = hiltViewModel())`.

The design spec calls for a "planeta girando" or something "mais criativo" instead of the old static `splashart.png` + blind 5s `Handler.postDelayed`. This task replaces both: navigation is driven by the real auth state (with a minimum visible duration so the animation isn't skipped on a fast network), and the visuals are a fully Compose-drawn scene — no static image assets.

Only the navigation-decision logic in `SplashViewModel` is unit-testable; the animation itself (`SplashScreen`) is verified visually in Task 14/16 once the app is runnable — there is no meaningful automated assertion for "does the planet look cool."

- [ ] **Step 1: Write the failing `SplashViewModel` test**

```kotlin
package com.blueplanet.app.splash.presentation

import app.cash.turbine.test
import com.blueplanet.app.MainDispatcherRule
import com.blueplanet.app.auth.domain.AuthRepository
import com.blueplanet.app.auth.domain.ObserveAuthStateUseCase
import com.blueplanet.app.core.Result
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

private class FakeAuthRepository(private val loggedIn: Boolean) : AuthRepository {
    override val currentUserId: String? = if (loggedIn) "u1" else null
    override fun observeAuthState(): Flow<Boolean> = flowOf(loggedIn)
    override suspend fun login(email: String, password: String) = Result.Success(Unit)
    override suspend fun register(email: String, password: String) = Result.Success("u1")
    override fun logout() = Unit
}

class SplashViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `reports true once the repository confirms a logged-in user`() = runTest {
        val viewModel = SplashViewModel(ObserveAuthStateUseCase(FakeAuthRepository(loggedIn = true)))

        viewModel.isLoggedIn.test {
            assertEquals(null, awaitItem())
            assertEquals(true, awaitItem())
        }
    }

    @Test
    fun `reports false when there is no logged-in user`() = runTest {
        val viewModel = SplashViewModel(ObserveAuthStateUseCase(FakeAuthRepository(loggedIn = false)))

        viewModel.isLoggedIn.test {
            assertEquals(null, awaitItem())
            assertEquals(false, awaitItem())
        }
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests "com.blueplanet.app.splash.presentation.SplashViewModelTest"`
Expected: FAIL — `SplashViewModel` is unresolved.

- [ ] **Step 3: Implement `SplashViewModel`**

```kotlin
package com.blueplanet.app.splash.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.blueplanet.app.auth.domain.ObserveAuthStateUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class SplashViewModel @Inject constructor(
    observeAuthStateUseCase: ObserveAuthStateUseCase,
) : ViewModel() {

    val isLoggedIn: StateFlow<Boolean?> = observeAuthStateUseCase()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
}
```

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew :app:testDebugUnitTest --tests "com.blueplanet.app.splash.presentation.SplashViewModelTest"`
Expected: PASS (2 tests).

- [ ] **Step 5: Implement the animated `SplashScreen`**

```kotlin
package com.blueplanet.app.splash.presentation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.blueplanet.app.core.theme.BluePlanetPrimary
import com.blueplanet.app.core.theme.BluePlanetPrimaryDark
import com.blueplanet.app.core.theme.BluePlanetSecondary
import com.blueplanet.app.core.theme.BluePlanetSurfaceDark
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private const val MIN_SPLASH_DURATION_MILLIS = 1200L

@Composable
fun SplashScreen(
    onNavigateToHome: () -> Unit,
    onNavigateToLogin: () -> Unit,
    viewModel: SplashViewModel = hiltViewModel(),
) {
    val isLoggedIn by viewModel.isLoggedIn.collectAsStateWithLifecycle()
    var minDurationElapsed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(MIN_SPLASH_DURATION_MILLIS)
        minDurationElapsed = true
    }

    LaunchedEffect(isLoggedIn, minDurationElapsed) {
        if (minDurationElapsed && isLoggedIn != null) {
            if (isLoggedIn == true) onNavigateToHome() else onNavigateToLogin()
        }
    }

    SplashAnimation()
}

@Composable
private fun SplashAnimation() {
    val infiniteTransition = rememberInfiniteTransition(label = "splash")

    val planetRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(animation = tween(14000, easing = LinearEasing)),
        label = "planetRotation",
    )
    val satelliteAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(animation = tween(6000, easing = LinearEasing)),
        label = "satelliteAngle",
    )
    val starTwinkle by infiniteTransition.animateFloat(
        initialValue = 0.2f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "starTwinkle",
    )

    var logoVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(300)
        logoVisible = true
    }

    val stars = remember { generateStars(count = 50) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.radialGradient(colors = listOf(BluePlanetPrimaryDark, BluePlanetSurfaceDark))),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            stars.forEach { star ->
                val phase = ((starTwinkle + star.phaseOffset) % 1f)
                drawCircle(
                    color = Color.White.copy(alpha = 0.3f + 0.7f * phase),
                    radius = star.radius,
                    center = Offset(star.x * size.width, star.y * size.height),
                )
            }
        }

        Box(modifier = Modifier.size(180.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val orbitRadius = this.size.minDimension / 2 * 0.85f
                val angleRad = Math.toRadians(satelliteAngle.toDouble())
                val satelliteX = center.x + orbitRadius * cos(angleRad).toFloat()
                val satelliteY = center.y + orbitRadius * sin(angleRad).toFloat() * 0.4f
                drawCircle(
                    color = Color.White.copy(alpha = 0.6f),
                    radius = 6.dp.toPx(),
                    center = Offset(satelliteX, satelliteY),
                )
            }
            Canvas(
                modifier = Modifier
                    .size(120.dp)
                    .graphicsLayer { rotationZ = planetRotation },
            ) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(BluePlanetSecondary, BluePlanetPrimary, BluePlanetPrimaryDark),
                        center = Offset(size.width * 0.35f, size.height * 0.35f),
                        radius = size.minDimension * 0.75f,
                    ),
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.08f),
                    radius = size.minDimension * 0.42f,
                    center = Offset(size.width * 0.6f, size.height * 0.65f),
                )
            }
        }

        AnimatedVisibility(
            visible = logoVisible,
            enter = fadeIn(tween(600)) + scaleIn(initialScale = 0.85f, animationSpec = tween(600)),
            modifier = Modifier.padding(top = 220.dp),
        ) {
            Text(text = "BluePlanet", color = Color.White, style = MaterialTheme.typography.headlineMedium)
        }
    }
}

private data class Star(val x: Float, val y: Float, val radius: Float, val phaseOffset: Float)

private fun generateStars(count: Int): List<Star> {
    val seededRandom = Random(42)
    return List(count) {
        Star(
            x = seededRandom.nextFloat(),
            y = seededRandom.nextFloat(),
            radius = 1f + seededRandom.nextFloat() * 2f,
            phaseOffset = seededRandom.nextFloat(),
        )
    }
}
```

- [ ] **Step 6: Run the unit test suite**

Run: `./gradlew :app:testDebugUnitTest`
Expected: BUILD SUCCESSFUL, 29 tests passed.

- [ ] **Step 7: Commit**

```bash
git add app/src/main/java/com/blueplanet/app/splash app/src/test/java/com/blueplanet/app/splash
git commit -m "feat: add animated splash screen with rotating planet, orbiting satellite, and starfield"
```

### Task 14: Navigation graph + MainActivity

**Files:**
- Create: `app/src/main/java/com/blueplanet/app/navigation/Routes.kt`
- Create: `app/src/main/java/com/blueplanet/app/navigation/BluePlanetNavHost.kt`
- Create: `app/src/main/java/com/blueplanet/app/MainActivity.kt`
- Modify: `app/src/main/AndroidManifest.xml`

**Interfaces:**
- Consumes: every `XScreen` composable from Tasks 7–13 (`LoginScreen`, `RegisterScreen`, `HomeScreen`, `PostDetailScreen`, `AddPostScreen`, `ProfileScreen`, `SplashScreen`) and `BluePlanetTheme` (Task 3).
- Produces: the app's single `Activity`, `MainActivity`, and the complete navigation graph. This is the first task where the app is actually runnable end-to-end.

- [ ] **Step 1: Define the routes**

```kotlin
package com.blueplanet.app.navigation

object Routes {
    const val SPLASH = "splash"
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val HOME = "home"
    const val ADD_POST = "add_post"
    const val PROFILE = "profile"
    const val POST_DETAIL = "post_detail/{postId}"

    fun postDetail(postId: String) = "post_detail/$postId"
}
```

- [ ] **Step 2: Build the `NavHost`**

```kotlin
package com.blueplanet.app.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.blueplanet.app.auth.presentation.LoginScreen
import com.blueplanet.app.auth.presentation.RegisterScreen
import com.blueplanet.app.feed.presentation.HomeScreen
import com.blueplanet.app.feed.presentation.PostDetailScreen
import com.blueplanet.app.post.presentation.AddPostScreen
import com.blueplanet.app.profile.presentation.ProfileScreen
import com.blueplanet.app.splash.presentation.SplashScreen

@Composable
fun BluePlanetNavHost(navController: NavHostController) {
    NavHost(navController = navController, startDestination = Routes.SPLASH) {
        composable(Routes.SPLASH) {
            SplashScreen(
                onNavigateToHome = {
                    navController.navigate(Routes.HOME) { popUpTo(Routes.SPLASH) { inclusive = true } }
                },
                onNavigateToLogin = {
                    navController.navigate(Routes.LOGIN) { popUpTo(Routes.SPLASH) { inclusive = true } }
                },
            )
        }
        composable(Routes.LOGIN) {
            LoginScreen(
                onLoginSuccess = {
                    navController.navigate(Routes.HOME) { popUpTo(Routes.LOGIN) { inclusive = true } }
                },
                onNavigateToRegister = { navController.navigate(Routes.REGISTER) },
            )
        }
        composable(Routes.REGISTER) {
            RegisterScreen(onRegisterSuccess = { navController.popBackStack() })
        }
        composable(Routes.HOME) {
            HomeScreen(
                onPostClick = { postId -> navController.navigate(Routes.postDetail(postId)) },
                onAddPostClick = { navController.navigate(Routes.ADD_POST) },
                onProfileClick = { navController.navigate(Routes.PROFILE) },
            )
        }
        composable(
            route = Routes.POST_DETAIL,
            arguments = listOf(navArgument("postId") { type = NavType.StringType }),
        ) {
            PostDetailScreen(onDeleted = { navController.popBackStack() })
        }
        composable(Routes.ADD_POST) {
            AddPostScreen(onPostCreated = { navController.popBackStack() })
        }
        composable(Routes.PROFILE) {
            ProfileScreen(
                onLogout = {
                    navController.navigate(Routes.LOGIN) { popUpTo(0) { inclusive = true } }
                },
            )
        }
    }
}
```

- [ ] **Step 3: `MainActivity`**

```kotlin
package com.blueplanet.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.navigation.compose.rememberNavController
import com.blueplanet.app.core.theme.BluePlanetTheme
import com.blueplanet.app.navigation.BluePlanetNavHost
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            BluePlanetTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    BluePlanetNavHost(navController = rememberNavController())
                }
            }
        }
    }
}
```

- [ ] **Step 4: Register `MainActivity` as the launcher in the manifest**

Modify `app/src/main/AndroidManifest.xml`, adding the `<activity>` block inside `<application>` (after the `android:theme` line, before `<meta-data>`):

```xml
        <activity
            android:name=".MainActivity"
            android:exported="true"
            android:theme="@style/Theme.BluePlanet">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
```

- [ ] **Step 5: Run the full unit test suite**

Run: `./gradlew :app:testDebugUnitTest`
Expected: BUILD SUCCESSFUL, 29 tests passed (unchanged — this task adds no new unit-testable logic).

- [ ] **Step 6: Build the debug APK**

Run: `./gradlew :app:assembleDebug`
Expected: BUILD SUCCESSFUL. This is the first point where a full `assembleDebug` is expected to work — if it fails on a missing `google-services.json`, confirm Task 1 Step 1 was completed (the file must exist locally at `app/google-services.json`, even though it's gitignored).

- [ ] **Step 7: Manual smoke test (run in Android Studio on Windows — cannot be automated in this environment)**

Install and launch the app on an emulator or device. Confirm:
- The splash animation plays (rotating planet, orbiting satellite, twinkling stars, fading-in "BluePlanet" text).
- It navigates to Login (no account yet) after ~1.2s minimum.
- Register → creates an account → returns to Login.
- Login → navigates to Home (empty feed is expected — no posts yet).
- Tapping the FAB opens Add Post; publishing with an image navigates back to Home and the new post appears.
- Tapping a post opens Post Detail; the delete button is visible only because you're the author; deleting returns to Home and the post is gone.
- The profile icon opens Profile, showing your name; changing the photo updates it; logout returns to Login.

- [ ] **Step 8: Commit**

```bash
git add app/src/main/java/com/blueplanet/app/navigation app/src/main/java/com/blueplanet/app/MainActivity.kt app/src/main/AndroidManifest.xml
git commit -m "feat: wire navigation graph and MainActivity — app is fully runnable"
```

### Task 15: Firestore security rules

**Files:**
- Create: `firestore.rules` (repo root)

**Interfaces:**
- Consumes: the data model from Task 4/6 (`users/{uid}` with a `name`/`photoUrl` field pair; `posts/{postId}` with an `authorUid` field).
- Produces: the committed rules file. Deploying it is a manual step (Firebase CLI + login), listed below.

- [ ] **Step 1: Write the rules file**

```
rules_version = '2';

service cloud.firestore {
  match /databases/{database}/documents {

    match /users/{userId} {
      allow read: if request.auth != null;
      allow write: if request.auth != null && request.auth.uid == userId;
    }

    match /posts/{postId} {
      allow read: if request.auth != null;
      allow create: if request.auth != null
                    && request.resource.data.authorUid == request.auth.uid;
      allow update, delete: if request.auth != null
                    && resource.data.authorUid == request.auth.uid;
    }
  }
}
```

- [ ] **Step 2: Deploy the rules (manual — requires the Firebase CLI and a login session)**

```bash
npm install -g firebase-tools   # if not already installed
firebase login
firebase use --add              # select the Firebase project created in Task 1
firebase deploy --only firestore:rules
```

Expected output ends with `✔  Deploy complete!`. If you'd rather not install the CLI, paste the contents of `firestore.rules` directly into the Firebase console under **Firestore Database → Rules** and click **Publish** — functionally identical.

- [ ] **Step 3: Commit**

```bash
git add firestore.rules
git commit -m "chore: add Firestore security rules restricting writes to resource owners"
```

### Task 16: README update + final manual verification

**Files:**
- Modify: `README.md`

**Interfaces:**
- Consumes: nothing new — this is documentation plus a manual verification pass over everything built in Tasks 1–15.

- [ ] **Step 1: Update `README.md`**

Replace the existing body (keep the contributors table) with a short description of the new stack. Insert this paragraph right after the opening `<p align="center">` image block and before the "Contributors" section:

```markdown
Reescrito em Kotlin + Jetpack Compose com Clean Architecture (domain/data/presentation
por feature), Hilt para injeção de dependência, Navigation Compose e Firebase
(Auth + Firestore + Storage). Projeto final do Curso de Desenvolvimento de Sistemas
SESI SENAI, por João Salvador e Erick Bertoti.
```

- [ ] **Step 2: Run the full unit test suite one last time**

Run: `./gradlew :app:testDebugUnitTest`
Expected: BUILD SUCCESSFUL, 29 tests passed.

- [ ] **Step 3: Full manual end-to-end verification (Android Studio on Windows — not automatable from this environment)**

Beyond the smoke test in Task 14 Step 7, walk through the edge cases the old Java code handled explicitly, confirming the rewrite matches or improves on them:
- Login with an invalid email format → "Email Inválido!" message shown.
- Login with a wrong password → "Erro ao fazer Login!" message shown (Firebase's generic invalid-credential case).
- Register with a password under 6 characters → "Digite uma senha com no mínimo 6 caracteres!".
- Register with an email already in use → "Email já utilizado, Utilize outro Email!".
- Register or Add Post with any blank required field → "Preencha todos os campos solicitados!", and no network call happens (add a temporary breakpoint or log if you want to confirm this — the unit tests in Tasks 4/6/11 already cover it, but seeing it on-device once is worth the two minutes).
- Deleting a post you don't own: confirm the delete button is simply not visible (the old app's Firebase rules never enforced this — Task 15's rules now do, so also try deleting another user's post directly via the Firebase console's rules simulator and confirm it's denied).
- Kill and relaunch the app while logged in: splash should skip straight to Home, not Login.
- Log out from Profile, then kill and relaunch: splash should go to Login.

- [ ] **Step 4: Commit**

```bash
git add README.md
git commit -m "docs: update README for the Kotlin/Compose rewrite"
```

- [ ] **Step 5: Open a pull request from `refactor/kotlin-compose-rewrite` into `master`**

```bash
git push -u origin refactor/kotlin-compose-rewrite
gh pr create --title "Rewrite: Kotlin + Jetpack Compose + Clean Architecture" --body "$(cat <<'EOF'
## Summary
- Full rewrite from Java/Views to Kotlin/Jetpack Compose with Clean Architecture (domain/data/presentation per feature).
- Backend unified on Firestore (Auth + Firestore + Storage); Realtime Database removed.
- New animated splash screen (rotating planet, orbiting satellite, twinkling starfield) replacing the old static image + blind delay.
- Firestore security rules restrict writes to resource owners.
- `google-services.json` no longer committed.

## Test plan
- [ ] `./gradlew :app:testDebugUnitTest` passes (29 tests)
- [ ] Manual walkthrough per Task 16 Step 3 of this plan
EOF
)"
```

---

## Self-Review Notes

- **Spec coverage:** every section of `docs/superpowers/specs/2026-07-19-kotlin-compose-rewrite-design.md` maps to a task — architecture (Tasks 4–13 structure), package layout (all tasks' file paths), Firestore data model (Tasks 4/6), security rules (Task 15), screens/navigation (Task 14), splash animation (Task 13), tests (unit tests throughout + one Compose UI test in Task 7), out-of-scope items (no like/comment code anywhere, no Realtime Database dependency added).
- **Type consistency:** `Result<T>`/`UiState<T>` (Task 2) are used with the same shape in every later task. `AuthRepository`/`UserRepository`/`PostRepository`/`ImageRepository` signatures defined in Tasks 4–6 are not altered by any later task — every presentation-layer test fakes them using the exact same method signatures.
- **No placeholders:** every step above contains real, complete code or a real shell command — none of this plan's steps say "add error handling" or "similar to Task N" without showing the code.

## Execution Handoff

Plan complete and saved to `docs/superpowers/plans/2026-07-19-kotlin-compose-rewrite.md`. Two execution options:

1. **Subagent-Driven (recommended)** — I dispatch a fresh subagent per task, review between tasks, fast iteration.
2. **Inline Execution** — Execute tasks in this session using executing-plans, batch execution with checkpoints.

Which approach?








