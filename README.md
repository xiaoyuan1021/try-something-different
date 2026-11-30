# Try Something Different V0.1

「换一点」的安卓首版。首页提供吃饭建议、周末活动和「三句话找矛盾」小游戏。建议、游戏、体验历史和推荐学习可离线使用，设置和历史保存在手机本地。

## 构建与安装

项目为 Kotlin、Jetpack Compose、Room 和 DataStore 的原生安卓单模块应用。最低支持 Android 8.0（API 26），编译使用 JDK 17、Android SDK 35 和 Gradle Wrapper 8.11.1。

在 Android Studio 打开项目根目录，选择 JDK 17，并通过 SDK Manager 安装 Android SDK 35、Build Tools 35.0.0 和 Platform Tools。命令行构建可通过 `ANDROID_HOME` 或本地 `local.properties` 的 `sdk.dir` 指向 SDK 目录。

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

调试包输出为 `app/build/outputs/apk/debug/app-debug.apk`，首版交付包位于 `dist/TrySomethingDifferent-v0.1.0-debug.apk`。可以直接传给手机安装，也可以在设备已通过 ADB 连接后运行 `adb install -r app/build/outputs/apk/debug/app-debug.apk`。

在已配置的这台 Windows 电脑上，可复用项目下的 JDK 17 和 Gradle 缓存。

```powershell
$env:JAVA_HOME = (Resolve-Path '.android-local/jdk-17').Path
$env:GRADLE_USER_HOME = (Resolve-Path '.android-local/gradle-cache').Path
$env:ANDROID_USER_HOME = (Resolve-Path '.android-local/adb-home').Path
.\gradlew.bat --offline :app:testDebugUnitTest :app:assembleDebug
```

## 首轮试用

- 首页点「换一点」获取吃饭建议。点「就这个」后，可从详情或历史补记「试了」和体验感受。
- 在「周末去哪」选择上海可查看首批有来源的真实地点。其他城市可以使用通用活动建议。地点详情包含地图搜索和复制入口。
- 完成一次体验后，在详情预览分享文字，再选择系统分享。地图由外部应用打开。
- 试跑 7 天，记录从打开到选中的时间、是否实际尝试以及感受。首轮目标为至少 3 次实际尝试。

内容与规则以《V0.1 开发文档》为准。地点核对来源和日期在随包内容中，Room 导出结构在 `app/schemas`。
