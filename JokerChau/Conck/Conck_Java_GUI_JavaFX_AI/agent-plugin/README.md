# Agent接入 插件

`Agent接入` 是一个独立的 `UiExtensionPlugin`，不依赖 FreeStyle 主题。
源码在 `agent-plugin/src/com/agent/`，打包后的 jar 是 `plugins/agent-access.jar`。

## 功能

- 设置窗口左侧栏的 **Agent接入** 页：
  - 提示“请输入你的api（该插件不会获取你的api）”；
  - 密码输入框（placeholder `请输入api……`），右侧是模型下拉栏；
  - 自动访问 `https://api.deepseek.com/models` 识别该 API 可用的模型；
  - 只有 API 验证成功且选择了模型，才显示主界面 **Agent** 按钮；
- 主界面“刷新”按钮右侧的 **Agent** 按钮：
  - API 无效/未选择模型时不可见；
  - 点击打开非模态聊天窗口，与原窗口可同时操作，并随主窗口关闭；
  - 聊天窗口只读显示当前模型，不提供思考强度或模型切换控件；
- 对话：
  - 调用 DeepSeek 的 `/chat/completions`；
  - 模型可以使用联系人工具（查询 / 添加 / 修改 / 加标签 / 删除）；
  - 工具执行前由主程序弹“提示”窗口询问是否同意；
  - 信息不足时模型可以直接向用户提问；
  - 支持简单 Markdown 渲染、多轮工具调用（最多 8 轮）。

## 数据与安全

- API Key、所选模型保存在本机 Java Preferences 中；
- API Key 仅用于访问 `api.deepseek.com`；
- 联系人操作通过 Conck 本地 Agent HTTP 接口（`agent-api.json` 中的 token）执行，每次仍需人工同意。

## 构建

先构建主项目（`mvn package`），然后在项目根目录打开 PowerShell：

```powershell
$out = "agent-plugin/build"
New-Item -ItemType Directory -Force "$out/classes" | Out-Null

javac -encoding UTF-8 -cp "target/jonck-1.0-SNAPSHOT.jar" `
  -d "$out/classes" `
  "agent-plugin/src/com/agent/AgentAccessPlugin.java" `
  "agent-plugin/src/com/agent/AgentChatWindow.java"

Copy-Item -Recurse "agent-plugin/src/META-INF" "$out/classes/"

jar --create --file "$out/agent-access.jar" -C "$out/classes" .

New-Item -ItemType Directory -Force "plugins" | Out-Null
Copy-Item "$out/agent-access.jar" "plugins/agent-access.jar"
```

## 使用

1. 打开设置 → **Agent接入**；
2. 输入 DeepSeek API Key，等待模型列表自动出现；
3. 在右侧下拉栏选择模型，主界面“刷新”右侧会出现 **Agent** 按钮；
4. 点击 **Agent** 开始聊天。模型要修改联系人时会先请你确认。

通用插件设置页/主界面按钮钩子见 `../plugins/README.md`。
