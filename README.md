# Try Something Different V0.5

「换一点」是一个安卓应用，提供连锁餐饮建议、周末活动、小游戏和羊毛日历。随包推荐、小游戏、体验历史和羊毛收藏可离线使用。

## V0.5 功能

- 首页提供四个独立入口。「今天吃什么」展示正餐，「今天喝什么」按果茶、奶茶和纯茶筛选。两页分别保存品牌、预算和可用时间。「查菜单」支持搜索品牌和商品、筛选公开价格及按公开价格排序，展开商品即可查看适用范围和来源。
- **周末去哪**可直接在上海、苏州、杭州、南京之间切换，按看景点、拍照打卡和散步筛选。「景点图集」同时显示符合条件的景点实拍和简介。点进地点可查看照片署名、交通和顺路美食，美食可打开地图找店。
- **地图攻略**在景点详情集成已核实的公开抖音原帖、随包路线提示和可点地图途经点。也可跳转小红书或抖音搜索。可选的 Brave 全网搜索使用个人 API 密钥，密钥只在当前应用进程中保留。
- **玩一局**提供「三句话找矛盾」和「戳泡泡」。泡泡以随机大小、颜色和速度漂浮，手指碰到即破，可以多指操作。破裂时有触感和可关闭的音效，音调随泡泡大小变化。
- **羊毛搜集**支持查看今日、每周和每月或限时线索，可搜索、收藏及新增个人记录。来自参考图的历史线索标有「待核实」。

## 更新菜单数据

用 Node.js 20 或更高版本运行采集脚本。它会核对已登记公开菜单的人民币价格，更新离线菜单并在数据变化时提高目录版本。重新打包后，覆盖安装也会导入新版菜单。商品详情显示价格范围、来源和记录日期，参考价会随门店、规格和渠道变化。

```powershell
node tools/refresh-chain-menu.mjs --check
node tools/refresh-chain-menu.mjs --dry-run
node tools/refresh-chain-menu.mjs --brand "Shake Shack" --dry-run
node tools/refresh-chain-menu.mjs
```

`--check` 离线校验当前菜单，`--dry-run` 联网预览变更，`--brand` 只核对指定品牌。可用 `--discover` 加采集器支持的公开茶饮菜单或宜家中国餐厅菜单地址列出候选条目。遇到暂时无法核对的条目，采集脚本会保留上次的价格和记录日期。

## 构建与安装

项目为 Kotlin、Jetpack Compose、Room 和 DataStore 的原生安卓单模块应用。最低支持 Android 8.0（API 26），编译使用 JDK 17、Android SDK 35 和 Gradle Wrapper 8.11.1。

在 Android Studio 打开项目根目录，选择 JDK 17，并通过 SDK Manager 安装 Android SDK 35、Build Tools 35.0.0 和 Platform Tools。命令行构建可通过 `ANDROID_HOME` 或本地 `local.properties` 的 `sdk.dir` 指向 SDK 目录。

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

调试包输出为 `app/build/outputs/apk/debug/app-debug.apk`，V0.5 测试包位于 `dist/TrySomethingDifferent-v0.5.0-debug.apk`。可以直接传给手机安装，也可以在设备已通过 ADB 连接后运行 `adb install -r app/build/outputs/apk/debug/app-debug.apk`。

在已配置的这台 Windows 电脑上，可复用项目下的 JDK 17 和 Gradle 缓存。

```powershell
$env:JAVA_HOME = (Resolve-Path '.android-local/jdk-17').Path
$env:GRADLE_USER_HOME = (Resolve-Path '.android-local/gradle-cache').Path
$env:ANDROID_HOME = (Resolve-Path '.android-local/sdk').Path
$env:ANDROID_USER_HOME = (Resolve-Path '.android-local/adb-home').Path
.\gradlew.bat --offline :app:testDebugUnitTest :app:assembleDebug
```

## 首轮试用

- 从首页选择正餐、饮品、出游或小游戏。点「就这个」后，可从详情或历史补记「试了」和体验感受。
- 「周末去哪」的城市选项可以直接切换。地点详情包含图片署名、地图搜索和交通提示，其他城市可以使用通用活动建议。
- 完成一次体验后，在详情预览分享文字，再选择系统分享。地图由外部应用打开。
- 试跑 7 天，记录从打开到选中的时间、是否实际尝试以及感受。首轮目标为至少 3 次实际尝试。

《V0.1 开发文档》记录了最初的产品目标和推荐规则。地点、菜单和优惠的出处在随包内容中，Room 导出结构在 `app/schemas`。
