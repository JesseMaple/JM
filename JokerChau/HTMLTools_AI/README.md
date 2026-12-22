# WebTool · 本地工具箱

WebTool 是一个自用的本地 HTML 工具箱：把常用的网站链接、待办记录、计算器、番茄钟、随机选择器收在一个入口页里，统一为毛玻璃 + 圆角的界面风格，可离线打开使用。

## 模块

| 文件 | 名称 | 功能 |
|---|---|---|
| `index.html` | 工具首页 | 网站链接导航 + 顶栏搜索 + 侧边目录；每个链接卡片自动统计数量 |
| `cal.html` | 简易计算器 | 加减乘除、百分号、退格、清空；底部可启动 `Calculator.exe` |
### 首页：`index.html`

- 顶部搜索支持连续字串和按顺序模糊匹配，`Ctrl + K` 聚焦搜索框；
- 目录、移动端快捷入口和链接数量会根据页面里的 `section.card` / `a.link` 自动生成；
- 新增链接：在对应卡片里加一行
  ```html
  <a class="link" href="https://example.com" target="_blank" rel="noopener">名字</a>
  ```
- 新增工具模块：按现有卡片格式加一个 `section.card`，链接数量、目录和搜索会自动包含它。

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
