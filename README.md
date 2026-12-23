# 圣诞魔法工坊 · Christmas Magic Workshop

**PICO 混合现实游戏 · 3.1.1**　[官网与原声试听](https://pasukalu.github.io/christmas-magic-workshop/) · [网页版播放器与独立雪村模块](https://github.com/Pasukalu/christmas-magic-workshop)

把雪景球放在桌上，伸手喂小鹿，画一枚邮戳，再为自己的雪村铺一圈铁轨。坐进驾驶室跑完第一圈，去纪念册里找一张极光列车纪念票。

<p><img src="docs/scene0.webp" width="32%" alt="圣诞树和小鹿"> <img src="docs/scene1.webp" width="32%" alt="极光列车驾驶室"> <img src="docs/scene2.webp" width="32%" alt="三枚午夜铃"></p>

这是完整的 Android 游戏工程，包含三章故事、手势交互、场景摆放、音乐挑战、雪村工坊和本地存档。可在本地构建，无需商店账号、发行签名或后台服务。仓库从 3.1.1 的源码快照开始。

## 构建与测试

使用 JDK 21、Android SDK Platform 35 和 Build Tools 35.0.0。设置 ANDROID_HOME 指向本机 Android SDK，或在根目录的 local.properties 中填写 sdk.dir。Gradle Wrapper 使用 8.13，首次构建需要联网下载依赖，包括 PICO Spatial SDK 6.3.4。

在项目根目录执行以下命令。Windows PowerShell 下将 ./gradlew 换成 .\gradlew.bat。

~~~sh
./gradlew testDebugUnitTest testShowcaseUnitTest
./gradlew assembleShowcase
~~~

产物位于 app/build/outputs/apk/showcase/app-showcase.apk。Showcase 使用本机调试签名。若设备已安装商店版，请使用独立测试设备或模拟器，签名不同会导致覆盖安装失败，卸载会清除进度。

## 体验

使用支持 Spatial、手势追踪与空间数据权限的 PICO 设备或兼容模拟器。普通 Android 手机无法完整运行空间场景。首次体验可选择悬浮雪村。进入「摆放 → 工坊 → 第一人称火车」，坐稳后点击发车，点击下车退出。可在「摆放 → 音乐」试听五首配乐并挑战双轨演奏。

## 阅读代码

| 功能 | 从这里开始 |
| --- | --- |
| 场景与交互 | [Studio.kt](app/src/main/java/Studio.kt)、[Hands.kt](app/src/main/java/Hands.kt) |
| 三章故事 | [Post.kt](app/src/main/java/Post.kt)、[PolarJourney.kt](app/src/main/java/PolarJourney.kt)、[EternalNight.kt](app/src/main/java/EternalNight.kt) |
| 雪村、轨道与首圈庆祝 | [VillagePlan.kt](app/src/main/java/VillagePlan.kt)、[VillageLife.kt](app/src/main/java/VillageLife.kt)、[VillageFestival.kt](app/src/main/java/VillageFestival.kt) |
| 音乐与谱面 | [Soundtrack.kt](app/src/main/java/Soundtrack.kt)、[ScoreMap.kt](app/src/main/java/ScoreMap.kt) |
| 单元测试 | [app/src/test/java](app/src/test/java) |

## 许可

本项目原创程序代码与测试采用 [MIT 许可](LICENSE)。游戏资源（包括音频、谱面、模型、插画、图标、截图和品牌标识）保留所有权利，随工程提供以便本地构建、学习和测试。再发行时请替换这些素材或另行取得授权。Gradle Wrapper、PICO SDK 及其他依赖遵循各自的许可。
