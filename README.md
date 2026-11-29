# SuperbWarfare 扩展：载具改装与新弹种

> An extension mod for [SuperbWarfare（卓越前线）](https://github.com/Mercurows/SuperbWarfare), featuring data-driven vehicle weapon presets and new ammunition types.

本项目基于 SuperbWarfare 官方扩展模组示例，现已扩展为一套**数据驱动的载具武器改装系统**，并加入了**雷达制导导弹**等新弹种。模组使用 Java + Kotlin 混合编写，运行于 Minecraft 1.20.1 / Forge 47.2.0。

## 核心特性

### 🔧 载具武器改装（Weapon Presets）

- **数据驱动**：在 `data/<命名空间>/weapon_presets/` 下用 JSON 为任意载具的每个武器槽位定义多套备选方案，无需改动 Java 代码。
- **原厂默认 + 自定义覆盖**：预设项不含 `Override` 时使用载具原厂武器；含 `Override` 时将其序列化写入武器 `GunData` 的 NBT，实现伤害、弹丸、弹药类型、射速、弹匣等参数的完整替换。
- **运行时切换**：通过 `/weaponpreset weapon set` 命令即时改装目标载具，装填流程会立即刷新；改装结果写入载具持久化数据，便于读档恢复与 UI 显示。
- **热重载**：`WeaponPresetLoader` 已注册为资源重载监听器，使用 Minecraft 的 `/reload` 即可重新读取全部改装配置。
- **内置方案**：已为 `superbwarfare:ztz_99a`（ZTZ-99A 主战坦克）提供主炮与机枪的改装预设。

### 🚀 新弹种 / 新武器

| 弹种 | 注册名 | 说明 |
| --- | --- | --- |
| 雷达制导导弹 | `extensiontest:radar_missile` | 自动锁定 48 格内、前方 45° 视锥内且视线无遮挡的目标；锁定后目标发光提示，载具/乘员收到导弹告警音；使用提前量解算持续修正弹道，目标丢失或被遮挡后自动重新搜索。弹药堆叠上限 4。 |
| 炮射导弹 | 99A 主炮预设 | 由主炮发射雷达制导导弹，伤害 500，弹丸存活 400 tick。 |
| 125mm 尾翼稳定脱壳穿甲弹 | 99A 主炮预设 | 伤害 800，初速 50，配备专属穿甲弹图标。 |
| 40mm 霰弹 / 榴弹 | 99A 武器站预设 | 霰弹一次发射 10 枚弹丸、散布 2；榴弹爆炸伤害 60、半径 7，8 发弹匣。 |

> 项目源自官方示例，保留了早期 Tom F7F 载具的模型与贴图资源；当前开发重心为改装系统与新弹种。

## 99A 内置改装方案

| 武器槽位 | 预设 0 | 预设 1 | 预设 2 |
| --- | --- | --- | --- |
| `Cannon`（主炮） | 原厂默认主炮 | 炮射导弹（雷达制导） | 125mm 尾翼稳定脱壳穿甲弹 |
| `PassengerMachineGun`（武器站） | 原厂默认机枪 | 40mm 霰弹 | 40mm 榴弹 |

## 命令用法

```
/weaponpreset weapon set <target> <slot> <presetIndex>
/weaponpreset reload
```

- `target`：目标载具实体（必须是卓越前线的 `VehicleEntity`）。
- `slot`：武器槽位名，如 `Cannon`、`PassengerMachineGun`。
- `presetIndex`：预设索引，从 `0` 开始，对应 JSON 数组中的顺序。

示例：

```
/weaponpreset weapon set @e[type=superbwarfare:ztz_99a] Cannon 2
```

`/weaponpreset reload` 用于输出重载提示；配置的实际重新读取由 Minecraft 的 `/reload` 触发（资源重载监听器已在模组入口注册）。

## 添加自定义改装配置

在 `src/main/resources/data/<命名空间>/weapon_presets/` 下新建 JSON，格式参考 [99a.json](src/main/resources/data/extensiontest/weapon_presets/99a.json)：

```json
{
  "id": "superbwarfare:ztz_99a",
  "Weapons": {
    "Cannon": [
      {
        "name": "weaponpreset.example.default.cannon"
      },
      {
        "name": "weaponpreset.example.custom.cannon",
        "Override": {
          "Name": "weaponpreset.example.custom.cannon",
          "Damage": 500,
          "Projectile": "extensiontest:radar_missile",
          "Velocity": 1,
          "AmmoType": ["extensiontest:radar_missile"],
          "Icon": "superbwarfare:textures/overlay/vehicle/weapon/icons/missile_9m120.png",
          "ProjectileLife": 400
        }
      }
    ]
  }
}
```

- `id`：载具实体 ID（如 `superbwarfare:ztz_99a`）；省略时以 JSON 文件路径作为 ID。
- `Weapons`：键为武器槽位名，值为预设数组；**无 `Override` 的项表示原厂默认武器**。
- `Override`：覆盖到 `GunData` 的字段，可用字段参考 SuperbWarfare 的武器配置（`Damage`、`Velocity`、`Magazine`、`RPM`、`Spread`、`Projectile`、`AmmoType`、`Icon`、`ExplosionDamage`、`ExplosionRadius` 等）。
- `name` / `Override.Name` 为翻译键，请在 `assets/<命名空间>/lang/zh_cn.json` 与 `en_us.json` 中添加对应文本。

## 构建与运行

环境要求：

- JDK 17（首次构建请确认 `gradle.properties` 中的 `org.gradle.java.home` 指向本机 JDK 17）
- Minecraft 1.20.1 / Forge 47.2.0
- Kotlin 2.0.0 + Kotlin for Forge 4.11.0
- 依赖模组：SuperbWarfare 0.8.x（CurseMaven）、GeckoLib 4.4.6、Curios 5.4.2

```bash
./gradlew build       # 构建，产物位于 build/libs
./gradlew runClient   # 启动测试客户端
./gradlew runServer   # 启动测试服务端（无界面）
./gradlew runData     # 生成数据文件
```

升级 SuperbWarfare 版本时，修改 `build.gradle` 中的 `curse.maven:superb-warfare-1218165:<文件ID>`。

## 项目结构

```
src/main/java/yuxihe/extensiontest/
├── ExtensionTest.java                 # 模组入口：注册实体、物品、命令与重载监听器
├── command/WeaponPresetCommand.java   # /weaponpreset 命令实现
├── data/WeaponPreset.kt               # 预设数据结构、管理器与资源重载监听器
├── entity/projectile/RadarMissile.kt  # 雷达制导导弹实体（自动搜索/追踪/告警）
└── init/                              # 实体、物品、渲染器、创造标签页注册
src/main/resources/
├── data/extensiontest/weapon_presets/99a.json   # 99A 武器改装预设
├── assets/extensiontest/lang/                   # 中英文翻译
└── assets/extensiontest/textures/               # 弹种图标与模型贴图
```

## 已知限制 / TODO

- 武器改装目前通过命令应用，尚未接入 SuperbWarfare 的游戏内载具改装界面。
- 自定义物品尚未直接注册进 SuperbWarfare 的容器与创造标签页（`ModTabs` 中保留 TODO）。
- 雷达制导导弹当前使用通用投射物渲染器，专属模型待补充。

## 许可证

- 代码：[GPL-3.0](LICENSE)
- 美术资源：版权所有，请勿分发。
