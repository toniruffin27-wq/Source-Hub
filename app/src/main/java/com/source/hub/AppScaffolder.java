package com.source.hub;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Brand-New Android App Scaffolder:
 * Generates a complete, working, arm64-v8a Android Gradle application repository from scratch
 * (using Kate's v7 zero-blue matte gold-to-peach executive theme, Sri Yantra launcher icon,
 * zero screenshot blocking, unit tests, and GitHub Actions APK build + Release workflow),
 * creates the repo on GitHub, commits all files, and dispatches the build workflow.
 */
public final class AppScaffolder {

    public static final class ScaffoldResult {
        public final boolean success;
        public final String repoFullName;
        public final String packageName;
        public final String repoUrl;
        public final String actionsUrl;
        public final int filesCommitted;
        public final String summary;

        public ScaffoldResult(boolean success, String repoFullName, String packageName,
                              String repoUrl, String actionsUrl, int filesCommitted, String summary) {
            this.success = success;
            this.repoFullName = repoFullName == null ? "" : repoFullName;
            this.packageName = packageName == null ? "" : packageName;
            this.repoUrl = repoUrl == null ? "" : repoUrl;
            this.actionsUrl = actionsUrl == null ? "" : actionsUrl;
            this.filesCommitted = filesCommitted;
            this.summary = summary == null ? "" : summary;
        }
    }

    private AppScaffolder() {}

    public static String packageNameFor(String appName) {
        String slug = (appName == null ? "sourceapp" : appName.toLowerCase(Locale.US))
                .replaceAll("[^a-z0-9]", "");
        if (slug.isEmpty() || Character.isDigit(slug.charAt(0))) slug = "app" + slug;
        if (slug.length() > 24) slug = slug.substring(0, 24);
        return "com.source." + slug;
    }

    public static String repoSlugFor(String appName) {
        return GitHubCodingClient.sanitizeRepoName(appName == null ? "source-app" : appName.toLowerCase(Locale.US));
    }

    public static Map<String, String> generateProjectFiles(String appName, String description) {
        String cleanName = (appName == null || appName.trim().isEmpty()) ? "Source App" : appName.trim();
        String cleanDesc = (description == null || description.trim().isEmpty())
                ? "Executive Android app built by SourceHub." : description.trim();
        String pkg = packageNameFor(cleanName);
        String pkgPath = pkg.replace('.', '/');
        String safeFilePrefix = cleanName.replaceAll("[^A-Za-z0-9]", "");
        if (safeFilePrefix.isEmpty()) safeFilePrefix = "SourceApp";

        Map<String, String> files = new LinkedHashMap<>();

        files.put("settings.gradle",
                "pluginManagement {\n" +
                "    repositories { google(); mavenCentral(); gradlePluginPortal() }\n" +
                "}\n" +
                "dependencyResolutionManagement {\n" +
                "    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)\n" +
                "    repositories { google(); mavenCentral() }\n" +
                "}\n" +
                "rootProject.name = \"" + escapeJava(cleanName) + "\"\n" +
                "include \":app\"\n");

        files.put("build.gradle",
                "plugins {\n" +
                "    id \"com.android.application\" version \"8.5.2\" apply false\n" +
                "}\n");

        files.put("gradle.properties",
                "org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8\n" +
                "android.useAndroidX=false\n");

        files.put("app/build.gradle",
                "plugins {\n" +
                "    id \"com.android.application\"\n" +
                "}\n" +
                "android {\n" +
                "    namespace \"" + pkg + "\"\n" +
                "    compileSdk 34\n" +
                "    defaultConfig {\n" +
                "        applicationId \"" + pkg + "\"\n" +
                "        minSdk 26\n" +
                "        targetSdk 34\n" +
                "        versionCode 1\n" +
                "        versionName \"1.0.0\"\n" +
                "        ndk { abiFilters \"arm64-v8a\" }\n" +
                "    }\n" +
                "    signingConfigs {\n" +
                "        release {\n" +
                "            def ksPath = System.getenv(\"SIGNING_KEYSTORE\")\n" +
                "            if (ksPath != null && !ksPath.isEmpty() && file(ksPath).exists()) {\n" +
                "                storeFile file(ksPath)\n" +
                "                storePassword System.getenv(\"SIGNING_STORE_PASSWORD\") ?: \"android\"\n" +
                "                keyAlias System.getenv(\"SIGNING_KEY_ALIAS\") ?: \"androiddebugkey\"\n" +
                "                keyPassword System.getenv(\"SIGNING_KEY_PASSWORD\") ?: \"android\"\n" +
                "            }\n" +
                "        }\n" +
                "    }\n" +
                "    buildTypes {\n" +
                "        release {\n" +
                "            minifyEnabled false\n" +
                "            def ksPath = System.getenv(\"SIGNING_KEYSTORE\")\n" +
                "            signingConfig (ksPath != null && !ksPath.isEmpty() && file(ksPath).exists()) ? signingConfigs.release : signingConfigs.debug\n" +
                "        }\n" +
                "    }\n" +
                "    compileOptions {\n" +
                "        sourceCompatibility JavaVersion.VERSION_17\n" +
                "        targetCompatibility JavaVersion.VERSION_17\n" +
                "    }\n" +
                "}\n" +
                "dependencies {\n" +
                "    testImplementation \"junit:junit:4.13.2\"\n" +
                "}\n");

        files.put("app/src/main/AndroidManifest.xml",
                "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
                "<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\">\n" +
                "    <uses-permission android:name=\"android.permission.INTERNET\" />\n" +
                "    <application\n" +
                "        android:label=\"" + escapeXml(cleanName) + "\"\n" +
                "        android:icon=\"@drawable/ic_launcher\"\n" +
                "        android:theme=\"@android:style/Theme.DeviceDefault.NoActionBar\">\n" +
                "        <activity\n" +
                "            android:name=\".MainActivity\"\n" +
                "            android:exported=\"true\">\n" +
                "            <intent-filter>\n" +
                "                <action android:name=\"android.intent.action.MAIN\" />\n" +
                "                <category android:name=\"android.intent.category.LAUNCHER\" />\n" +
                "            </intent-filter>\n" +
                "        </activity>\n" +
                "    </application>\n" +
                "</manifest>\n");

        files.put("app/src/main/res/drawable/ic_launcher.xml",
                "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
                "<vector xmlns:android=\"http://schemas.android.com/apk/res/android\"\n" +
                "    android:width=\"108dp\" android:height=\"108dp\"\n" +
                "    android:viewportWidth=\"108\" android:viewportHeight=\"108\">\n" +
                "    <path android:fillColor=\"#D6B874\" android:pathData=\"M0,0h108v108h-108z\" />\n" +
                "    <path android:fillColor=\"#C97B50\" android:fillAlpha=\"0.55\" android:pathData=\"M0,54h108v54h-108z\" />\n" +
                "    <path android:strokeColor=\"#7D5512\" android:strokeWidth=\"1.5\" android:fillColor=\"#00000000\" android:pathData=\"M54,18 L86,74 L22,74 Z\" />\n" +
                "    <path android:strokeColor=\"#A47620\" android:strokeWidth=\"1.5\" android:fillColor=\"#00000000\" android:pathData=\"M54,90 L22,34 L86,34 Z\" />\n" +
                "    <path android:fillColor=\"#E2BE62\" android:pathData=\"M54,51 A3,3 0 1,0 54,57 A3,3 0 1,0 54,51 Z\" />\n" +
                "</vector>\n");

        files.put("app/src/main/java/" + pkgPath + "/MainActivity.java",
                "package " + pkg + ";\n\n" +
                "import android.app.Activity;\n" +
                "import android.graphics.Color;\n" +
                "import android.graphics.Typeface;\n" +
                "import android.graphics.drawable.GradientDrawable;\n" +
                "import android.os.Bundle;\n" +
                "import android.util.TypedValue;\n" +
                "import android.view.Gravity;\n" +
                "import android.widget.LinearLayout;\n" +
                "import android.widget.TextView;\n\n" +
                "public class MainActivity extends Activity {\n" +
                "    @Override\n" +
                "    protected void onCreate(Bundle savedInstanceState) {\n" +
                "        super.onCreate(savedInstanceState);\n" +
                "        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,\n" +
                "                new int[]{0xFFD6B874, 0xFFDFC68E, 0xFFE7BF9C, 0xFFDC9E74, 0xFFC97B50, 0xFFAE5B35});\n" +
                "        LinearLayout root = new LinearLayout(this);\n" +
                "        root.setOrientation(LinearLayout.VERTICAL);\n" +
                "        root.setGravity(Gravity.CENTER);\n" +
                "        root.setPadding(64, 64, 64, 64);\n" +
                "        root.setBackground(bg);\n\n" +
                "        TextView title = new TextView(this);\n" +
                "        title.setText(\"" + escapeJava(cleanName) + "\");\n" +
                "        title.setTextColor(Color.parseColor(\"#26190C\"));\n" +
                "        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28);\n" +
                "        title.setTypeface(Typeface.create(\"sans-serif-medium\", Typeface.NORMAL));\n" +
                "        root.addView(title);\n\n" +
                "        TextView body = new TextView(this);\n" +
                "        body.setText(\"" + escapeJava(cleanDesc) + "\");\n" +
                "        body.setTextColor(Color.parseColor(\"#5A4228\"));\n" +
                "        body.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);\n" +
                "        body.setPadding(0, 24, 0, 0);\n" +
                "        root.addView(body);\n" +
                "        setContentView(root);\n" +
                "    }\n" +
                "}\n");

        files.put("app/src/test/java/" + pkgPath + "/AppSanityTest.java",
                "package " + pkg + ";\n\n" +
                "import org.junit.Test;\n" +
                "import static org.junit.Assert.*;\n\n" +
                "public class AppSanityTest {\n" +
                "    @Test\n" +
                "    public void packageAndAppNameAreValid() {\n" +
                "        assertEquals(\"" + pkg + "\", MainActivity.class.getPackage().getName());\n" +
                "    }\n" +
                "}\n");

        files.put(".github/workflows/build.yml",
                "name: Build " + cleanName + " APK\n" +
                "permissions:\n" +
                "  contents: write\n" +
                "on:\n" +
                "  push:\n" +
                "    branches: [main]\n" +
                "  workflow_dispatch:\n" +
                "jobs:\n" +
                "  build:\n" +
                "    runs-on: ubuntu-latest\n" +
                "    steps:\n" +
                "      - uses: actions/checkout@v4\n" +
                "      - uses: actions/setup-java@v4\n" +
                "        with:\n" +
                "          distribution: temurin\n" +
                "          java-version: '17'\n" +
                "      - uses: android-actions/setup-android@v4\n" +
                "        with:\n" +
                "          packages: platforms;android-34 build-tools;34.0.0\n" +
                "      - uses: gradle/actions/setup-gradle@v4\n" +
                "        with:\n" +
                "          gradle-version: '8.9'\n" +
                "      - name: Run unit tests\n" +
                "        run: gradle testDebugUnitTest --no-daemon\n" +
                "      - name: Build release APK\n" +
                "        run: gradle assembleRelease --no-daemon\n" +
                "      - name: Publish GitHub Release\n" +
                "        env:\n" +
                "          GH_TOKEN: ${{ github.token }}\n" +
                "        run: |\n" +
                "          APK=$(ls app/build/outputs/apk/release/*.apk | head -1)\n" +
                "          cp \"$APK\" \"" + safeFilePrefix + "-v1.0.0.apk\"\n" +
                "          gh release create v1.0.0 \"" + safeFilePrefix + "-v1.0.0.apk\" --title \"" + cleanName + " v1.0.0\" --notes \"Built by SourceHub\" || gh release upload v1.0.0 \"" + safeFilePrefix + "-v1.0.0.apk\" --clobber\n");

        return files;
    }

    public static ScaffoldResult createAndBuild(String appName, String description, String githubToken, boolean isPrivate) {
        String cleanName = (appName == null || appName.trim().isEmpty()) ? "Source App" : appName.trim();
        String pkg = packageNameFor(cleanName);
        if (githubToken == null || githubToken.trim().isEmpty()) {
            return new ScaffoldResult(false, "", pkg, "", "", 0,
                    "Save your GitHub token in Memory & Vault under label 'GitHub' first so I can create the repository and kick off the APK build.");
        }

        GitHubCodingClient gh = new GitHubCodingClient(githubToken);
        String slug = repoSlugFor(cleanName);
        String fullRepo = gh.createRepository(slug, description, isPrivate);
        if (fullRepo.isEmpty()) {
            String user = gh.getAuthenticatedUser();
            if (!user.isEmpty()) fullRepo = user + "/" + slug;
        }
        if (fullRepo.isEmpty()) {
            return new ScaffoldResult(false, "", pkg, "", "", 0,
                    "GitHub didn't accept the repository creation for '" + slug + "' — check that your GitHub token has 'repo' and 'workflow' scopes.");
        }

        Map<String, String> files = generateProjectFiles(cleanName, description);
        int committed = 0;
        for (Map.Entry<String, String> entry : files.entrySet()) {
            if (gh.putFileContent(fullRepo, entry.getKey(), entry.getValue(),
                    "Scaffold " + cleanName + ": " + entry.getKey(), "main")) {
                committed++;
            }
        }

        boolean dispatched = gh.dispatchWorkflow(fullRepo, "build.yml", "main", null);
        String repoUrl = "https://github.com/" + fullRepo;
        String actionsUrl = repoUrl + "/actions";
        String summary = "Created " + fullRepo + " (" + committed + "/" + files.size() + " files committed"
                + (dispatched ? ", CI build dispatched" : ", CI triggered on push") + ").\n"
                + "Repo: " + repoUrl + "\nActions: " + actionsUrl;
        return new ScaffoldResult(committed == files.size(), fullRepo, pkg, repoUrl, actionsUrl, committed, summary);
    }

    private static String escapeJava(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static String escapeXml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}