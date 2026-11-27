package com.example.model

data class ProjectTemplateSpec(
    val id: String,
    val title: String,
    val description: String,
    val defaultLanguage: CodeLanguage,
)

object ProjectTemplates {
    val allTemplates = listOf(
        ProjectTemplateSpec(
            id = "Empty Compose Activity",
            title = "Empty Compose Activity",
            description = "Android app with Jetpack Compose UI, Manifest & Gradle config",
            defaultLanguage = CodeLanguage.KOTLIN,
        ),
        ProjectTemplateSpec(
            id = "Java Android App",
            title = "Java Android App",
            description = "Classic Java Activity with XML layout & resources",
            defaultLanguage = CodeLanguage.JAVA,
        ),
        ProjectTemplateSpec(
            id = "Android XML Layout",
            title = "XML UI Kit",
            description = "Android XML layout & theme resources with live preview",
            defaultLanguage = CodeLanguage.XML,
        ),
        ProjectTemplateSpec(
            id = "Web Starter (HTML/CSS/JS)",
            title = "Web Starter",
            description = "Interactive HTML5, CSS3 & JavaScript app with live browser preview",
            defaultLanguage = CodeLanguage.HTML,
        ),
        ProjectTemplateSpec(
            id = "Python CLI Script",
            title = "Python CLI",
            description = "Executable Python script with helper modules",
            defaultLanguage = CodeLanguage.PYTHON,
        ),
        ProjectTemplateSpec(
            id = "C++ Console App",
            title = "C / C++ Console",
            description = "C++ console application with header utilities",
            defaultLanguage = CodeLanguage.CPP,
        ),
        ProjectTemplateSpec(
            id = "Blank App",
            title = "Blank Workspace",
            description = "Minimal starter file for any selected language",
            defaultLanguage = CodeLanguage.KOTLIN,
        ),
    )

    fun generateStarterFiles(
        projectName: String,
        packageName: String,
        language: CodeLanguage,
        template: String,
    ): List<Triple<String, Boolean, String>> {
        val pkgPath = packageName.replace('.', '/')
        val cleanName = projectName.filter { it.isLetterOrDigit() }.ifBlank { "MyApp" }

        return when {
            template == "Web Starter (HTML/CSS/JS)" || language in listOf(
                CodeLanguage.HTML,
                CodeLanguage.CSS,
                CodeLanguage.JAVASCRIPT,
            ) -> listOf(
                Triple("index.html", false, """<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>$projectName</title>
  <link rel="stylesheet" href="styles.css" />
</head>
<body>
  <main class="card">
    <div class="badge">&lt;/&gt; CODE SPACE</div>
    <h1>$projectName</h1>
    <p>Built live on mobile with HTML, CSS &amp; JavaScript.</p>
    <button id="actionBtn">Tap Counter: 0</button>
  </main>
  <script src="app.js"></script>
</body>
</html>"""),
                Triple("styles.css", false, """body {
  margin: 0;
  min-height: 100vh;
  display: grid;
  place-items: center;
  background: linear-gradient(135deg, #090d18, #1a103d);
  color: #f1f5f9;
  font-family: system-ui, sans-serif;
}
.card {
  background: rgba(22, 29, 51, 0.9);
  border: 1px solid #00e5ff;
  border-radius: 20px;
  padding: 28px;
  text-align: center;
  max-width: 300px;
}
.badge {
  color: #00e5ff;
  font-weight: 700;
  font-size: 12px;
  letter-spacing: 1px;
}
button {
  margin-top: 16px;
  padding: 12px 20px;
  border: none;
  border-radius: 12px;
  background: linear-gradient(90deg, #00e5ff, #9d4edd);
  color: #061018;
  font-weight: 700;
  cursor: pointer;
}"""),
                Triple("app.js", false, """let count = 0;
const btn = document.getElementById("actionBtn");
if (btn) {
  btn.addEventListener("click", () => {
    count = count + 1;
    btn.textContent = "Tap Counter: " + count;
    console.log("Button clicked! count =", count);
  });
}
console.log("$projectName initialized");"""),
            )

            language == CodeLanguage.PYTHON -> listOf(
                Triple("main.py", false, """# $projectName - Python Runner
def greet(name):
    return "Hello, " + name + " from CODE SPACE!"

print(greet("$cleanName"))

total = 0
for i in range(1, 6):
    total = total + i
    print("Step", i, "-> total =", total)

print("Completed successfully!")"""),
                Triple("utils.py", false, """def square(x):
    return x * x

def clamp(value, low, high):
    if value < low:
        return low
    if value > high:
        return high
    return value"""),
            )

            language == CodeLanguage.CPP -> listOf(
                Triple("main.cpp", false, """#include <iostream>
using namespace std;

int main() {
    cout << "CODE SPACE C++ Runner" << endl;
    int sum = 0;
    for (int i = 1; i <= 5; i++) {
        sum = sum + i;
        cout << "i = " << i << ", sum = " << sum << endl;
    }
    return 0;
}"""),
                Triple("math_utils.h", false, """#ifndef MATH_UTILS_H
#define MATH_UTILS_H

int addNumbers(int a, int b) {
    return a + b;
}

#endif"""),
            )

            language == CodeLanguage.JAVA -> listOf(
                Triple("app", true, ""),
                Triple("app/src", true, ""),
                Triple("app/src/main", true, ""),
                Triple("app/src/main/java", true, ""),
                Triple("app/src/main/res", true, ""),
                Triple("app/src/main/res/layout", true, ""),
                Triple("app/src/main/java/$pkgPath/MainActivity.java", false, """package $packageName;

public class MainActivity {
    public static void main(String[] args) {
        String appName = "$projectName";
        System.out.println("Launching " + appName);
        int buildNumber = 1;
        for (int i = 1; i <= 3; i++) {
            System.out.println("Module " + i + " ready for build " + buildNumber);
        }
    }
}"""),
                Triple("app/src/main/res/layout/activity_main.xml", false, """<?xml version="1.0" encoding="utf-8"?>
<LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:orientation="vertical"
    android:gravity="center"
    android:padding="24dp">

    <TextView
        android:id="@+id/titleText"
        android:layout_width="wrap_content"
        android:layout_height="wrap_content"
        android:text="$projectName"
        android:textSize="24sp" />

    <Button
        android:id="@+id/startButton"
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:text="Launch Action" />
</LinearLayout>"""),
                Triple("app/src/main/AndroidManifest.xml", false, defaultManifestXml(packageName, projectName)),
                Triple("app/build.gradle.kts", false, defaultBuildGradle(packageName)),
            )

            language == CodeLanguage.XML -> listOf(
                Triple("res", true, ""),
                Triple("res/layout", true, ""),
                Triple("res/values", true, ""),
                Triple("res/layout/activity_main.xml", false, """<?xml version="1.0" encoding="utf-8"?>
<LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:orientation="vertical"
    android:padding="20dp">

    <TextView
        android:id="@+id/headerTitle"
        android:layout_width="wrap_content"
        android:layout_height="wrap_content"
        android:text="$projectName UI"
        android:textSize="22sp" />

    <EditText
        android:id="@+id/inputField"
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:hint="Enter your email" />

    <Button
        android:id="@+id/primaryBtn"
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:text="Continue" />
</LinearLayout>"""),
                Triple("res/values/strings.xml", false, """<resources>
    <string name="app_name">$projectName</string>
</resources>"""),
            )

            else -> listOf(
                Triple("app", true, ""),
                Triple("app/src", true, ""),
                Triple("app/src/main", true, ""),
                Triple("app/src/main/java", true, ""),
                Triple("app/src/main/res", true, ""),
                Triple("app/src/main/res/layout", true, ""),
                Triple("app/src/main/java/$pkgPath/MainActivity.kt", false, """package $packageName

fun main() {
    val appTitle = "$projectName"
    println("Starting " + appTitle)
    var tasksReady = 0
    for (i in 1..4) {
        tasksReady = tasksReady + 1
        println("Task #" + i + " compiled")
    }
    println("All " + tasksReady + " tasks ready!")
}

@Composable
fun AppScreen() {
    Column {
        Text("$projectName")
        Text("Built inside CODE SPACE Mobile IDE")
        Button("Get Started")
        Button("Settings")
    }
}"""),
                Triple("app/src/main/res/layout/activity_main.xml", false, """<?xml version="1.0" encoding="utf-8"?>
<LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:orientation="vertical"
    android:gravity="center"
    android:padding="24dp">

    <TextView
        android:id="@+id/appHeader"
        android:layout_width="wrap_content"
        android:layout_height="wrap_content"
        android:text="$projectName"
        android:textSize="24sp" />

    <Button
        android:id="@+id/buildAction"
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:text="Open Workspace" />
</LinearLayout>"""),
                Triple("app/src/main/AndroidManifest.xml", false, defaultManifestXml(packageName, projectName)),
                Triple("app/build.gradle.kts", false, defaultBuildGradle(packageName)),
            )
        }
    }

    fun defaultFileContent(fileName: String, packageName: String): String {
        val lower = fileName.lowercase()
        val baseName = fileName.substringBeforeLast('.').ifBlank { "NewFile" }
        return when {
            lower.endsWith(".kt") -> """package $packageName

fun ${baseName.replaceFirstChar { it.lowercase() }}Demo() {
    println("Running $baseName")
}"""
            lower.endsWith(".java") -> """package $packageName;

public class $baseName {
    public static void main(String[] args) {
        System.out.println("Running $baseName");
    }
}"""
            lower.endsWith(".xml") -> """<?xml version="1.0" encoding="utf-8"?>
<LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:orientation="vertical"
    android:padding="16dp">

    <TextView
        android:layout_width="wrap_content"
        android:layout_height="wrap_content"
        android:text="$baseName" />
</LinearLayout>"""
            lower.endsWith(".html") -> """<!DOCTYPE html>
<html>
<head><title>$baseName</title></head>
<body>
  <h1>$baseName</h1>
</body>
</html>"""
            lower.endsWith(".css") -> """/* Styles for $baseName */
body {
  font-family: sans-serif;
  background: #0b0e17;
  color: #f8fafc;
}"""
            lower.endsWith(".js") -> """// Script: $fileName
console.log("Loaded $fileName");"""
            lower.endsWith(".py") -> """# Python module: $fileName
print("Loaded $fileName")"""
            lower.endsWith(".c") || lower.endsWith(".cpp") -> """#include <iostream>
using namespace std;

int main() {
    cout << "Running $fileName" << endl;
    return 0;
}"""
            else -> "// $fileName\n"
        }
    }

    fun defaultManifestXml(packageName: String, appName: String): String = """<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    package="$packageName">

    <uses-permission android:name="android.permission.INTERNET" />

    <application
        android:label="$appName"
        android:allowBackup="true">
        <activity
            android:name=".MainActivity"
            android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>"""

    fun defaultBuildGradle(
        packageName: String,
        minSdk: Int = 24,
        targetSdk: Int = 36,
        versionCode: Int = 1,
        versionName: String = "1.0.0",
        dependencies: List<String> = listOf(
            "androidx.core:core-ktx:1.15.0",
            "androidx.compose.material3:material3:1.3.1",
        ),
    ): String {
        val depsBlock = dependencies.joinToString("\n") { "    implementation(\"$it\")" }
        return """plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "$packageName"
    compileSdk = $targetSdk

    defaultConfig {
        applicationId = "$packageName"
        minSdk = $minSdk
        targetSdk = $targetSdk
        versionCode = $versionCode
        versionName = "$versionName"
    }
}

dependencies {
$depsBlock
}"""
    }
}
