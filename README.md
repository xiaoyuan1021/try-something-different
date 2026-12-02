# Try Something Different V0.11

「换一点」是一个安卓应用，提供连锁餐饮建议、周末活动、小游戏和官方优惠活动。随包推荐、小游戏、体验历史和羊毛收藏可离线使用。

Android 安装包可通过[免注册加速下载](https://gh-proxy.org/https://github.com/xiaoyuan1021/try-something-different/releases/download/v0.11.2/TrySomethingDifferent-v0.11.2-debug.apk)或 [GitHub 正式发布页](https://github.com/xiaoyuan1021/try-something-different/releases/tag/v0.11.2)获取。安装后可在「设置 → 应用更新」获取新版。

## iPhone 开发版

`ios` 分支从 Android v0.11.5 开始开发。当前可在 iPhone 上离线浏览正餐和饮品、翻卡、查看商品配图和菜单图鉴、缩放定位商品，并用「就这个」把所选商品加入本机最近选择。菜单、商品来源和图片直接取自 Android 随包资源。共享 Kotlin 界面和数据代码在 `shared`，iOS 入口和 Xcode 工程在 `iosApp`。

在 Mac 上安装 Xcode、对应的 iPhone 模拟器和 JDK 17。指定 `JAVA_HOME` 后打开 `iosApp/TrySomethingDifferent.xcodeproj`，选择 `TrySomethingDifferent` 和一台 iPhone 模拟器，点击运行。首次构建会下载 Gradle 和 Kotlin/Native 依赖。共享层测试可在 Windows、Linux 或 macOS 上执行。

```sh
./gradlew :shared:jvmTest
xcodebuild -project iosApp/TrySomethingDifferent.xcodeproj -scheme TrySomethingDifferent \
  -destination 'generic/platform=iOS Simulator' build
```

在 Xcode 里用 Product → Test 可验证翻卡、打开图鉴和重启恢复选择。iPhone 开发版当前覆盖餐饮流程，以下 Android 功能说明列出完整版的范围。

## V0.11 功能

- 冷启动时，桌面图标里的双星轻轻转亮，然后淡入应用。关闭系统动画后直接进入，返回应用可接着上次的操作。

- 首页提供四个独立入口。「今天吃什么」展示正餐，「今天喝什么」按果茶、奶茶、纯茶和咖啡筛选。两页分别保存品牌、精确到分的预算和可用时间。随包菜单含 32 个品牌、498 项菜品或饮品规格，另有 13 项到店团购报价。咖啡收录瑞幸咖啡 10 款、库迪咖啡 5 款、幸运咖 4 款、星巴克 10 款。选择奶茶可按品牌查看爷爷不泡茶。茶百道的咖啡也可在咖啡分类查到。兰州拉面收录 15 项，包括牛肉炒刀削面和红烧牛肉刀削面。沙县小吃收录 39 项，老乡鸡收录 34 项，茉莉奶白收录 32 项。208 项附公开参考价，57 项附历史样本价，233 项需向门店查价。历史样本会显示规格、来源和日期。推荐先按预算、时段和会员条件筛团购，再显示普通菜单。双人餐、双杯饮品都按整份支付金额比较。「团购套餐」直接在应用里列出整份报价、明细、份数、适用门店、核销限制和报价日期，断网也能浏览。餐饮团购默认跨城市浏览，使用时按券上列出的范围和参与门店核销。周末行程可以单独选城。门店名单尚未公开的套餐会标明适用门店待核对，过期报价仅供回看。「查菜单」支持搜索品牌和商品、筛选公开价格及按公开价格排序，展开商品即可查看适用范围和来源。
- 正餐、饮品和周末推荐均可上滑看下一张、下滑回看，轻点卡片看详情，点「就这个」才会写入体验历史。筛选、菜单和景点图集都保留独立入口。推荐卡按商品 ID、品牌和完整品名匹配配图，70 款有逐张核对的图鉴裁图，另有 5 款有独立授权的实拍。实拍在卡上标明拍摄规格，例如星巴克的大杯冰饮，详情可查看拍摄门店、作者、原图和许可。团购和缺少已核对配图的商品显示文字卡。大字体或较矮屏幕使用带来源和规格文字的缩略图。幸运咖青提冰萃咖、芭乐冰拿铁等 8 款单品可在详情或菜单打开相关抖音原帖。
- 在正餐或茶饮推荐页点「菜单图鉴」可离线浏览 18 张用户提供的菜单。可按品牌筛选，左右翻页，双指缩放并拖动查看价目表。145 款商品能从详情打开对应图鉴，共有 160 处定位，其中 14 处标出价目表上的同名品名行。有多个来源时，可点「其他来源」打开同款的门店价目表。点「定位此款」或「定位价目行」可放大查看，点「还原」回到整页。图中价格与热量保留原来的门店或测评口径。
- **周末去哪**可直接在上海、苏州、杭州、南京之间切换，按看景点、拍照打卡和散步筛选。「景点图集」按条件浏览四城 48 个地点，离线收录 82 张实拍；34 个地点可在详情中切换照片，查看逐张说明和授权。点进地点可查看照片署名、交通和顺路美食，美食可打开地图找店。
- **地图攻略**在景点详情集成已核实的公开抖音原帖、随包路线提示和可点地图途经点。也可跳转小红书或抖音搜索。可选的 Brave 全网搜索使用个人 API 密钥，密钥只在当前应用进程中保留。
- **玩一局**里的「茶饮进化 · 2048」用 12 阶原创茶饮插画做棋子。滑动整盘，让相同茶饮相遇，从嫩茶芽、茉莉茶包、珍珠奶茶一路合到星光茶盏和月桂茶壶。移动、普通合成和高阶合成有不同反馈，音效和震动可以分别关闭。支持撤销、续局及茶饮图鉴。「戳泡泡」支持多指，水滴声的音高会随泡泡大小和连击变化。「星河来信」可翻开 16 张夜空卡，配对八组原创星座，收集八封短信。没有倒计时，离开后可以续玩。翻牌和重读来信时都有翻页声，配对与通关各有旋律。快速翻下一张牌时，旋律和翻页声可以同时播放。静音选择保存在本机。三个游戏都增加了里程碑反馈，集齐八封来信、首次合成 2048 或棋盘走满后，可在结局弹窗里决定下一步。离开游戏时会保存尚未确认的结局。
- **羊毛清单**按品牌官方活动、AI 平台活动、银行卡立减金浏览。列表显示活动摘要，展开「活动详情」即可查看参与资格、步骤和官方出处。消费券和信用卡活动退出公开清单。
- **应用更新**位于设置页，读取本仓库最新正式 Release。默认使用免注册的 GH-Proxy 免费加速线路，连接失败时自动转到 GitHub。设置中可手动选线，支持后台下载、暂停和继续，切出应用后仍可下载。支持断点的线路会从已保存的字节继续。设置页显示进度，开启通知可在通知栏查看和暂停。加速线路的发布清单由应用签名密钥签署。仓库和附件公开，无需登录。选择下载后校验文件大小、SHA-256、应用包名、版本和签名，确认后交给 Android 安装。

## 更新菜单数据

用 Node.js 20 或更高版本运行采集脚本。它会核对已登记公开菜单的人民币价格，更新离线菜单并在数据变化时提高目录版本。重新打包后，覆盖安装也会导入新版菜单。商品详情显示价格范围、来源和记录日期，参考价会随门店、规格和渠道变化。

```powershell
node tools/refresh-chain-menu.mjs --check
node tools/refresh-chain-menu.mjs --dry-run
node tools/refresh-chain-menu.mjs --brand "塔斯汀" --dry-run
node tools/refresh-chain-menu.mjs
```

`--menu-sheets` 按已登记的图鉴与图片 SHA-256 离线导入品名，价格留待门店核对。`--check` 离线校验当前菜单，`--dry-run` 联网预览变更，`--brand` 只核对指定品牌。可用 `--discover` 加采集器支持的公开茶饮菜单地址列出候选条目。遇到暂时无法核对的条目，采集脚本会保留上次的价格和记录日期。

团购更新与普通菜单使用不同的来源。下列命令按顺序校验随包报价、在线预览差异和写入已确认的同规格报价。每个团购保留报价日期和适用条件，报价超过七天或已过活动期限就退出推荐；会员限定价和早餐券另按资格、时段筛选。实时库存需到所选门店确认。

```powershell
node tools/refresh-dining-deals.mjs --validate
node tools/refresh-dining-deals.mjs --dry-run
node tools/refresh-dining-deals.mjs --apply
node tools/refresh-benefits.mjs --check
node tools/refresh-benefits.mjs --dry-run
node tools/check-outing-assets.mjs
node tools/check-food-photos.mjs
```

更新餐饮图片时，先对照原图确认完整品名、裁图范围和已知规格。菜单图鉴校验会将原图及定位信息与 `tools/menu-sheet-reviews.json` 中的已复核指纹比对。

## 构建与安装

项目为 Kotlin、Jetpack Compose、Room 和 DataStore 的原生安卓单模块应用。最低支持 Android 8.0（API 26），编译使用 JDK 17、Android SDK 35 和 Gradle Wrapper 8.11.1。

在 Android Studio 打开项目根目录，选择 JDK 17，并通过 SDK Manager 安装 Android SDK 35、Build Tools 35.0.0 和 Platform Tools。命令行构建可通过 `ANDROID_HOME` 或本地 `local.properties` 的 `sdk.dir` 指向 SDK 目录。

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

调试包输出为 `app/build/outputs/apk/debug/app-debug.apk`，V0.11.2 测试包位于 `dist/TrySomethingDifferent-v0.11.2-debug.apk`。可以直接传给手机安装，也可以在设备已通过 ADB 连接后运行 `adb install -r app/build/outputs/apk/debug/app-debug.apk`。

在已配置的这台 Windows 电脑上，可复用项目下的 JDK 17 和 Gradle 缓存。

```powershell
$env:JAVA_HOME = (Resolve-Path '.android-local/jdk-17').Path
$env:GRADLE_USER_HOME = (Resolve-Path '.android-local/gradle-cache').Path
$env:ANDROID_HOME = (Resolve-Path '.android-local/sdk').Path
$env:ANDROID_USER_HOME = (Resolve-Path '.android-local/adb-home').Path
.\gradlew.bat --offline :app:testDebugUnitTest :app:assembleDebug
```

## 发布测试包

使用已登录的 GitHub CLI，从已推送到 main 的干净工作目录运行以下脚本。将版本号和说明文件换成本次发布值，并使用与上个测试包相同的签名证书。脚本先校验目录、运行测试和构建，再将 APK、兼容旧版的清单和已签名清单上传到草稿，并在验证后公开发布。

```powershell
.\tools\publish-android.ps1 -Tag v0.11.2 -NotesFile .\dist\Release-v0.11.2.md -Offline
```

上传使用 Windows 自带的 `curl.exe`。网络失败后可用相同的版本、说明和构建产物重跑命令，脚本会复用大小和 SHA-256 一致的附件。它只会清理当前草稿内已空置至少 4 分钟的零字节 `starter` 附件，遇到不同内容或可能仍在上传的附件会停止并保留现场。

## 首轮试用

- 从首页选择正餐、饮品、出游或小游戏。点「就这个」后，可从详情或历史补记「试了」和体验感受。
- 「周末去哪」的城市选项可以直接切换。地点详情包含图片署名、地图搜索和交通提示，其他城市可以使用通用活动建议。
- 完成一次体验后，在详情预览分享文字，再选择系统分享。地图由外部应用打开。
- 试跑 7 天，记录从打开到选中的时间、是否实际尝试以及感受。首轮目标为至少 3 次实际尝试。

《V0.1 开发文档》记录了最初的产品目标和推荐规则。地点、菜单和优惠的出处在随包内容中，Room 导出结构在 `app/schemas`。
