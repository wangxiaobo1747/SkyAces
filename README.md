# 像素飞机大战 · Sky Aces

一款用 **Kotlin 和 Android Canvas** 开发的离线竖版街机游戏。单指拖动战机，穿过岛链，逐级解锁散射和双僚机。想直接体验 Boss 战，可以从主菜单进入「首领挑战」，以固定四级火力挑战赤隼。

<p align="center">
  <img src="docs/images/menu.png" width="23%" alt="主菜单与模式选择">
  <img src="docs/images/islands.png" width="23%" alt="岛链上空的普通模式">
  <img src="docs/images/falcon.png" width="23%" alt="双僚机迎战赤隼">
  <img src="docs/images/beam.png" width="23%" alt="赤隼的第二阶段光束攻击">
</p>

## 运行游戏

需要 JDK 21、Android SDK 36.1 和 Android 7.0（API 24）或更高版本的设备或模拟器。首次构建需要联网下载 Gradle 和依赖。

1. 克隆仓库，使用 Android Studio 打开包含 `settings.gradle.kts` 的项目根目录。
2. 等待 Gradle 同步完成，选择 `app` 运行配置与目标设备。
3. 点击 **Run**。如果按钮为灰色，先在 Build 窗口检查同步结果，再确认 Device Manager 里有已启动的设备。

也可以在配置好 Android SDK 的终端中运行以下命令。Windows 下将 `./gradlew` 换为 `gradlew.bat`。

```sh
git clone https://github.com/wangxiaobo1747/SkyAces.git
cd SkyAces
./gradlew assembleDemo testDebugUnitTest lintDebug
adb install -r app/build/outputs/apk/demo/app-demo.apk
```

Demo 使用本机的 Android 调试证书签名，仅供试玩。仓库不含签名密钥。

## 玩法

- **移动**　按住屏幕任意位置拖动，战机跟随手指位移并自动开火。手指可以放在战机下方，避免遮挡视野。
- **计分**　不足 1 万分时保留六位像素数字。从 1 万分起用「万」，从 1 亿分起用「亿」，最多保留两位小数，直接截去余数。暂停和结算时可查看本局完整得分。最高分按 64 位整数保存，首次运行时自动迁移旧纪录。
- **成长**　累计击毁 5、14、26 个目标后依次解锁双排、扇形散射和双僚机。之后每再击毁 16 个目标升一级。连续跨过多个等级可逐次选择，升级时战场冻结。
- **强化**　普通模式初始单发伤害为 0.8。每次升级二选一，攻速或单发伤害增加基础值的 10%。主机与僚机都受益。攻速最高为基础值的 3 倍，达到上限后仍可强化伤害。受伤只断连击，不丢强化，重开重置。
- **敌军**　普通模式三种敌机的初始耐久依次为 2、3、5，坦克为 12。每过 20 秒、每击破一架首领，新出现的普通敌人和坦克的耐久分别提高基础值的 10%、25%。在场敌人不会突然回血。随着战斗推进，编队出现更频繁，敌弹更快，速度逐渐接近上限。每波首领的耐久继续增加。
- **补给**　护盾提供 3 秒保护，急救包恢复 1 点生命，炸弹清除屏幕上的普通敌人和敌弹。
- **首领战**　普通模式开局 20 秒后赤隼登场。半血后它会追踪战机，锁定后预警 1.05 秒。等红色虚线停住，再横移到双翼都离开预警区的位置。
- **计时挑战**　固定四级火力、单发伤害 1 和 270 点首领耐久，单独计时，不触发升级选项。计时从入场开始，扣除暂停时间，在最后一次有效命中时停止。最快纪录与普通模式最高分分别保存在设备上。

## 代码导览

| 模块 | 实现要点 |
| --- | --- |
| [GameView.kt](app/src/main/java/com/xiaobo/skyaces/GameView.kt) | 触控坐标换算、帧调度、失焦暂停与存档。单帧最多累计 80 毫秒，避免短时卡顿造成大幅跳跃。 |
| [Battle.kt](app/src/main/java/com/xiaobo/skyaces/Battle.kt) | 纯 Kotlin 战斗模拟。以 1/120 秒为固定步长推进移动、碰撞、道具、火力升级与结算。 |
| [Falcon.kt](app/src/main/java/com/xiaobo/skyaces/Falcon.kt) 和 [FalconArt.kt](app/src/main/java/com/xiaobo/skyaces/FalconArt.kt) | 将首领行为与绘制分开，预警和光束判定共用中心位置与半宽。 |
| [Art.kt](app/src/main/java/com/xiaobo/skyaces/Art.kt) 和 [Scene.kt](app/src/main/java/com/xiaobo/skyaces/Scene.kt) | 预生成海面、岛屿和云层位图，循环复用，绘制视差滚动、受击闪白和爆炸粒子。 |
| [GameAudio.kt](app/src/main/java/com/xiaobo/skyaces/GameAudio.kt) | 用 SoundPool 播放短音效，用 MediaPlayer 切换普通模式和首领战的背景音乐。 |

## 测试

[BattleTest](app/src/test/java/com/xiaobo/skyaces/BattleTest.kt)、[FalconTest](app/src/test/java/com/xiaobo/skyaces/FalconTest.kt)、[ProgressionTest](app/src/test/java/com/xiaobo/skyaces/ProgressionTest.kt) 和 [ScoreTest](app/src/test/java/com/xiaobo/skyaces/ScoreTest.kt) 共 30 项 JUnit 测试，覆盖高分显示与溢出保护、同帧重复命中、暂停冻结、重开、连升选择、攻速与伤害、敌军成长、预警与闪避、击破计时等场景。长时用例通过自动续盾模拟 10 分钟战斗，检查场上对象数量，并验证连续重开 100 次后的状态。

## 许可与素材

- 项目代码使用 [MIT 许可证](LICENSE)。开发过程中使用了 AI 编程辅助。
- 战机、道具、地图等像素素材和应用图标来自 Kenney 的 [Pixel Shmup](https://kenney.nl/assets/pixel-shmup)，采用 [CC0](https://creativecommons.org/publicdomain/zero/1.0/)。
- 主菜单封面由 AI 生成，详见[封面提示词](docs/封面提示词.md)。音效和配乐由 [tools/audio.py](tools/audio.py) 合成，构建时无需安装 Python。
- Gradle Wrapper 保留其 [Apache 2.0 许可证](docs/Apache-2.0.txt)。
