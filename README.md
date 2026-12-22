# DispenserPlus

> Paper/Purpur 1.21.11 插件 · 仓库 `dispenser-plus` · 版本 `1.1.0`

## 简介

发射器可以使用工具破坏前方方块，并给正前方一格的玩家或动物投喂食物。所有开关和可调数值都在 `config.yml` 中，并使用中文注释。

## 功能

- **工具破坏**
  - 发射器内放入配置允许的工具（默认剪刀、镐、斧、铲、锄、剑），可破坏正前方方块，按玩家破坏方式掉落并给经验。
  - 默认不消耗工具耐久；可在配置中开启耐久消耗。
  - 工具类型、经验掉落和耐久消耗均可独立开关。
- **实体投喂**
  - 食物只作用于正前方一格内的实体，随机选择并跳过不满足条件的实体。
  - 玩家：饥饿值低于配置阈值时立即进食并应用食物效果；创造/旁观则跳过。
  - 成年动物：原版繁殖食物且未处于待繁殖/繁殖冷却时进入待繁殖；幼年动物：喂食加速成长。
  - 剩余物（碗、玻璃瓶等）的处理方式可配置为丢在脚下、放入背包或丢弃。
  - 如果正前方所有实体都不满足条件，则不取消事件，由原版发射器投掷物品。
- **原版优先**
  - 任何原版发射器有行为的物品完全交给原版处理，不覆盖。
- **可调参数**
  - 玩家最大饥饿值、动物待繁殖 tick、幼年成长除数、剩余物处理模式、`tools.*` 工具类型开关。
  - `/dispenserplus reload` 可热重载配置（包括工具列表、喂食阈值和剩余物模式）。

## 命令

| 命令 | 用法 | 说明 | 权限 |
| --- | --- | --- | --- |
| `dispenserplus` | `/dispenserplus reload` | 重载配置 | `dispenserplus.admin` |

## 权限

| 权限 | 说明 | 默认 |
| --- | --- | --- |
| `dispenserplus.admin` | 使用 `/dispenserplus reload` | `op` |

## 配置

默认配置见 [`src/main/resources/config.yml`](src/main/resources/config.yml)，所有注释均为中文。首次启动后在 `plugins/DispenserPlus/config.yml` 生成。

主要配置段：

- `features.*`：工具破块、动物喂食、玩家喂食开关。
- `tools.*`：允许使用的工具种类。
- `settings.*`：经验掉落、工具耐久、玩家最大饥饿值、动物待繁殖 tick、幼年成长除数、剩余物处理模式。

注意：

- 如果服务器同时安装 PurpurExtras，请关闭其 `dispenser.break-blocks` 下的 tool 相关选项，避免它先于本插件处理发射器。
- 本插件只处理没有原版发射器行为的物品；剪刀、骨粉、刷怪蛋等有原版行为的物品仍按原版执行。

## 构建

### 环境要求

- JDK 21
- Paper API 1.21.11（`paper-api-1.21.11-R0.1-SNAPSHOT.jar`）
- Paper API 的传递依赖（Adventure 4.26.1、Gson 2.13.2 等）；通过 `-LibsDir` 指定所在目录

### 编译

在仓库根目录执行：

```powershell
pwsh ./build.ps1 `
  -JdkHome "C:\path\to\jdk-21" `
  -PaperApiJar "C:\path\to\paper-api-1.21.11-R0.1-SNAPSHOT.jar" `
  -LibsDir "C:\path\to\libs"
```

说明：

- 如果 JDK 21 的 `javac` 已在 `PATH` 中，可以省略 `-JdkHome`。
- `-LibsDir` 会加入目录下所有 `.jar`，其中需要包含 Paper API 的传递依赖（Adventure、Gson、bungeecord-chat 等）。
- 产物：`dist/DispenserPlus.jar`；仓库中已包含由当前源码构建的产物。

## 源码结构

```text
src/main/java/      Java 源码
src/main/resources/ plugin.yml、默认 config.yml
build.ps1           构建脚本
dist/               编译后的插件 jar
```
