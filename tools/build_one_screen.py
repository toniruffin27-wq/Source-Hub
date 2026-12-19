#!/usr/bin/env python3
"""Generate and compile a one-screen Android app. Used by build-app.yml."""
import json
import os
import pathlib
import re
import shutil
import subprocess
import sys

NAME = os.environ.get("APP_NAME", "").strip()
PACKAGE = os.environ.get("APP_PACKAGE", "").strip()
TITLE = os.environ.get("APP_TITLE", "").strip()
SCREEN = os.environ.get("APP_SCREEN", "")
LINK = os.environ.get("APP_LINK", "").strip()


def fail(message):
    print(message, file=sys.stderr)
    sys.exit(1)


if not re.fullmatch(r"[A-Za-z][A-Za-z0-9-]{0,30}", NAME) or NAME.lower() == "sourcehub":
    fail("bad name")
if not re.fullmatch(r"[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*)+", PACKAGE):
    fail("bad package")
if len(TITLE) == 0 or len(TITLE) > 60:
    fail("bad title")
if len(SCREEN.strip()) == 0 or len(SCREEN) > 2000:
    fail("bad screen")
if LINK and (not LINK.startswith("https://") or any(ch in LINK for ch in " \n\"'")):
    fail("bad link")

ROOT = pathlib.Path("/tmp/one-screen-app")
if ROOT.exists():
    shutil.rmtree(ROOT)
APP = ROOT / "app"
JAVA_DIR = APP / "src" / "main" / "java" / pathlib.Path(*PACKAGE.split("."))
RES = APP / "src" / "main" / "res"
JAVA_DIR.mkdir(parents=True)
(RES / "drawable").mkdir(parents=True)
(RES / "values").mkdir(parents=True)


def xml_text(value):
    return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")


(ROOT / "settings.gradle").write_text(
    """pluginManagement {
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
rootProject.name = "OneScreen"
include ":app"
""",
    encoding="utf-8",
)
(ROOT / "build.gradle").write_text(
    'plugins {\n    id "com.android.application" version "8.5.2" apply false\n}\n',
    encoding="utf-8",
)
(ROOT / "gradle.properties").write_text(
    "android.useAndroidX=true\norg.gradle.jvmargs=-Xmx2g\n",
    encoding="utf-8",
)
(APP / "build.gradle").write_text(
    """plugins {
    id "com.android.application"
}

android {
    namespace "%s"
    compileSdk 34

    defaultConfig {
        applicationId "%s"
        minSdk 24
        targetSdk 34
        versionCode 1
        versionName "1.0.0"
    }

    compileOptions {
        sourceCompatibility JavaVersion.VERSION_17
        targetCompatibility JavaVersion.VERSION_17
    }
}
"""
    % (PACKAGE, PACKAGE),
    encoding="utf-8",
)

permissions = ""
if LINK:
    permissions = '    <uses-permission android:name="android.permission.INTERNET" />\n'
(APP / "src" / "main" / "AndroidManifest.xml").write_text(
    """<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
%s    <application
        android:label="@string/app_name"
        android:icon="@drawable/ic_launcher"
        android:theme="@android:style/Theme.DeviceDefault.Light.NoActionBar">
        <activity
            android:name=".MainActivity"
            android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>
"""
    % permissions,
    encoding="utf-8",
)
(RES / "values" / "strings.xml").write_text(
    '<resources><string name="app_name">%s</string></resources>\n' % xml_text(NAME),
    encoding="utf-8",
)
(RES / "drawable" / "ic_launcher.xml").write_text(
    """<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="oval">
    <solid android:color="#E6BE68" />
</shape>
""",
    encoding="utf-8",
)

button = ""
if LINK:
    button = """
        Button open = new Button(this);
        open.setText("Open link");
        open.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(%s)));
            }
        });
        col.addView(open);
""" % json.dumps(LINK)

java = """package %s;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(48, 48, 48, 48);
        col.setBackgroundColor(0xFFFBF7EE);
        TextView title = new TextView(this);
        title.setText(%s);
        title.setTextSize(28);
        title.setTextColor(0xFF2A1A04);
        col.addView(title);
        TextView body = new TextView(this);
        body.setText(%s);
        body.setTextSize(18);
        body.setTextColor(0xFF2A1A04);
        col.addView(body);
        %s
        setContentView(col);
    }
}
""" % (PACKAGE, json.dumps(TITLE), json.dumps(SCREEN), button)
(JAVA_DIR / "MainActivity.java").write_text(java, encoding="utf-8")
pathlib.Path("/tmp/one-screen-name.txt").write_text(NAME, encoding="utf-8")
print("generated", JAVA_DIR / "MainActivity.java")

if os.environ.get("SKIP_GRADLE") == "1":
    sys.exit(0)

apk_dir = APP / "build" / "outputs" / "apk" / "debug"
subprocess.run(["gradle", "assembleDebug", "--no-daemon", "--stacktrace"], cwd=ROOT, check=True)
apks = list(apk_dir.glob("*.apk"))
if not apks:
    fail("no apk")
print(apks[0])
pathlib.Path("/tmp/one-screen-apk-path.txt").write_text(str(apks[0]), encoding="utf-8")
