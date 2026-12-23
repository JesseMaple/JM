# WebTool · 本地工具箱

WebTool 是一个自用的本地 HTML 工具箱：把常用的网站链接、待办记录、计算器、番茄钟、随机选择器、Markdown 预览、图片转换器收在一个入口页里，统一为毛玻璃 + 圆角的界面风格，可离线打开使用。不定期更新。

## 模块

| 文件 | 名称 | 功能 |
|---|---|---|
| `index.html` | 工具首页 | 网站链接导航 + 顶栏搜索 + 侧边目录；每个链接卡片自动统计数量 |
| `cal.html` | 简易计算器 | 加减乘除、百分号、退格、清空；底部可启动 `Calculator.exe` |
| `LiveToday.html` | “今日事” | 目标小记整合页：待办输入、标签、记录视图、搜索、勾选完成、删除确认、导出 JSON |
| `pomodoro.html` | 番茄钟 | 专注 / 短休息 / 长休息、开始暂停、重置、跳过、完成计数、提示音、时长设置 |
| `random.html` | 随机选择器 | 每行一个候选、抽一个或多个、允许重复、滚动动画、最近记录、本地保存 |
| `markdown.html` | Markdown 预览 | 左右分栏实时预览，支持常用语法、自动保存、导入 `.md`、复制、导出 HTML |
| `image.html` | 图片转换器 | PNG / JPEG / ICO 互转，纯前端 Canvas 处理，支持 ICO 多尺寸、JPEG 质量与透明背景 |

### 首页：`index.html`

- 顶部搜索支持连续字串和按顺序模糊匹配，`Ctrl + K` 聚焦搜索框；
- 目录、移动端快捷入口和链接数量会根据页面里的 `section.card` / `a.link` 自动生成；
- 新增链接：在对应卡片里加一行
  ```html
  <a class="link" href="https://example.com" target="_blank" rel="noopener">名字</a>
  ```
- 新增工具模块：按现有卡片格式加一个 `section.card`，链接数量、目录和搜索会自动包含它。

### “今日事”：`LiveToday.html`

- 每行一条待办；行首可加标签，支持两种写法：
  ```text
  [学习] 背单词
  #运动 跑步 3 公里
  ```
- 写入状态：**保存 / 清除 / 记录**；
- 记录状态：
  - 输入区变成待办列表，标签显示在每条待办第一行左上角；
  - 左侧勾选框，勾选后文字加删除线；
  - 右侧删除按钮，确认后才删除；
  - 顶部标题变成搜索栏，模糊匹配内容、标签、完成状态；
  - **保存 → 导出** 当前显示的待办为 JSON；
  - **记录 → 返回** 回到写入状态；
- 数据保存在 `localStorage` 的 `todayThings.v1`；首次打开会合并旧的四类目标小记键（`itemsToday`、`studyStuff`、`gameStuff`、`sportsStuff`）。

### 番茄钟：`pomodoro.html`

- 默认专注 25 分钟、短休息 5 分钟、长休息 15 分钟；
- 专注结束后自动切到短休息，每完成 4 个番茄进入长休息；
- 开始 / 暂停 / 继续 / 重置 / 跳过；
- 完成时播放提示音，可开关；
- 今日完成数量按日期保存到 `localStorage`（`pomodoroStats.v1`）；
- 可在“时长设置”里修改三个阶段时长（`pomodoroSettings.v1`）；
- 页面标题同步显示倒计时；
- 配色为鲜红 + 橙色。

### 随机选择器：`random.html`

- 每行一个候选项，实时显示候选数量；
- 可设置抽取个数（1–50），可选择是否允许重复；
- 抽取时有滚动动画（`prefers-reduced-motion` 时跳过动画）；
- 单个结果显示大字，多个结果显示为标签；
- 保存最近 10 条抽取记录，可清空；
- `Ctrl + Enter` 也可触发抽取；
- 候选项、设置和记录保存在 `localStorage`（`randomChooser.v1`）。

### Markdown 预览：`markdown.html`

- 左边写 Markdown，右边实时渲染预览；
- 支持标题、粗体/斜体/删除线、行内代码与代码块、引用、无序/有序列表、任务列表、表格、链接、图片、分隔线；
- 支持把 `.md` / `.txt` 文件拖入编辑区，或通过“打开 .md”按钮载入；
- 草稿自动保存到 `localStorage`（`markdownDraft.v1`）；
- 工具栏提供复制 Markdown、导出 HTML、清空；`Ctrl + S` 也可导出 HTML；
- 支持基本防 XSS：原始 HTML 会被转义，非 http/https/mailto 等协议链接不生成可点击地址。

### 图片转换器：`image.html`

- 支持读入 PNG、JPEG、ICO、WebP、BMP，输出 PNG、JPEG、ICO；
- 全部在浏览器本地用 Canvas 处理，不上传服务器；
- 支持点击选择或把图片拖进区域，显示原图尺寸和大小；
- 输出 JPEG 可调质量（10%–100%）并选择透明区域的填充背景色；
- 输出 ICO 可勾选 16/32/48/64/128/256 多种尺寸：16–128 以 32 位 BMP 条目写入，256 以 PNG 压缩条目写入（现代 Windows 资源管理器/浏览器可正常识别；部分很老的图标读取器可能只认 BMP 条目）；
- 转换完成后可在页面预览并下载结果。

### 通用计算器按钮

浏览器不能直接启动本地 exe，因此 `cal.html` 里的“通用计算器”按钮通过本机小服务启动同目录的 `Calculator.exe`：

1. 双击 `start_calculator_tool.bat`（需要 Python 3）；
2. 保持黑色服务窗口打开；
3. 在打开的 `cal.html` 中点击“通用计算器”。

相关文件：

- `calculator_server.py`：仅监听 `127.0.0.1:8765`，提供 `POST /launch-calculator` 接口；页面通过 `fetch` 调用；
- `start_calculator_tool.bat`：启动服务并打开 `cal.html`；
- `Calculator.exe`：被启动的程序。

不想用本地服务时，直接关掉服务窗口即可，其余 HTML 页面不受影响；也可以不启动服务而直接双击 HTML 文件使用其它模块。

## 运行

- 直接双击 `index.html` 即可打开工具箱；
- 如需用“通用计算器”按钮：先运行 `start_calculator_tool.bat`；
- 所有页面均为本地静态文件，不需要联网，也不会修改系统注册表。

## 数据存储

各工具的数据均保存在浏览器的 `localStorage` 中：

| 页面 | key |
|---|---|
| 今日事 | `todayThings.v1` |
| 番茄钟设置 | `pomodoroSettings.v1` |
| 番茄钟今日完成数 | `pomodoroStats.v1` |
| 随机选择器 | `randomChooser.v1` |
| Markdown 草稿 | `markdownDraft.v1` |

不同浏览器或清空站点数据会导致记录丢失；需要备份“今日事”时，可在记录视图点击“导出”保存 JSON 文件。
