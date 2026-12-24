# FreeStyle 主题与 UI 插件

`FreeStyle` 是一个 `ThemePlugin + ConfigurablePlugin` 插件，源码在
`freestyle-plugin/src/com/freestyle/FreeStylePlugin.java`，打包后的 jar 在
`plugins/freestyle.jar`。

## 功能

- 六种预设配色：明黄、天蓝、绯红、桃夭、天青、鲜橙；
- 没有背景图片时，控件使用所选预设自己的不透明配色方案；
- 选择一张本地图片作为背景后，控件切换为透明、黑色文字/边框，并可用滑块调整背景图片透明度；
- 动态效果：
  - 无（默认）
  - 流星：从右上往左下的带光带拖尾光球
  - 飘雪：白色小圆点飘落，控件出现结霜边框/冰光
  - 绵雨：雨线落下，以及控件前层随机滑落的雨滴
- 控件样式（在背景图片模式下生效）：
  - 无
  - 毛玻璃：控件半透明白底、柔和边框
  - 液体玻璃：半透明渐变、光泽和阴影
- 设置会通过 Java Preferences 记住。

## 使用

1. 打开设置 → 主题，在“主题与UI插件”区域点击 `FreeStyle · FreeStyle`；
2. 打开设置 → 插件，在 `FreeStyle` 那一行点“设置”调整预设、背景、动态效果和控件样式；

Agent 接入是一个独立插件（`plugins/agent-access.jar`，源码在 `agent-plugin/`），
不属于 FreeStyle。

## 构建

先构建主项目（`mvn package`），然后在项目根目录打开 PowerShell：

```powershell
$out = "freestyle-plugin/build"
New-Item -ItemType Directory -Force "$out/classes" | Out-Null

javac -encoding UTF-8 -cp "target/jonck-1.0-SNAPSHOT.jar" `
  -d "$out/classes" `
  "freestyle-plugin/src/com/freestyle/FreeStylePlugin.java"

Copy-Item -Recurse "freestyle-plugin/src/META-INF" "$out/classes/"

jar --create --file "$out/freestyle.jar" -C "$out/classes" .

New-Item -ItemType Directory -Force "plugins" | Out-Null
Copy-Item "$out/freestyle.jar" "plugins/freestyle.jar"
```

通用的主题/UI 插件与设置界面钩子说明见 `../plugins/README.md`。
