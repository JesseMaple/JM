# Conck 本地 Agent 接口

Conck 启动后会开启一个只绑定 `127.0.0.1` 的本地 HTTP JSON 服务，并在运行目录写入
`agent-api.json`：

```json
{
  "url": "http://127.0.0.1:17888/agent",
  "token": "每次启动随机生成",
  "protocol": "Conck Agent HTTP JSON v1"
}
```

Agent 框架读取这个文件，带上 `X-Agent-Token` 请求头 POST 到 `url` 即可。
端口从 17888 开始尝试，被占用时会自动往后找；实际端口以文件为准。

## 请求格式

```json
{
  "operations": [
    {
      "op": "search_contacts",
      "arguments": { "query": "张" }
    }
  ]
}
```

一次可以带 1~30 个操作。无论多少个操作，**每次请求只会弹出一个标题为“提示”的窗口**，
内容为：

```text
Agent准备执行查询联系人、修改联系人的操作，是否同意
```

只有用户点“同意”后才会真正执行；点“拒绝”返回：

```json
{ "ok": false, "approved": false, "error": "用户拒绝了操作" }
```

## 支持的操作

| op | arguments | 返回 data |
|---|---|---|
| `list_contacts` | 无 | 所有联系人数组 |
| `search_contacts` | `query`：字符串 | 匹配的联系人数组 |
| `get_contact` | `name`：完整姓名 | 同名联系人数组（可能为空或多个） |
| `add_contact` | `contact`：联系人对象 | 新联系人 |
| `update_contact` | `name`：现有唯一姓名；`contact`：要修改的字段（name 可改） | 修改后的联系人 |
| `add_tags` | `name`：现有唯一姓名；`tags`：字符串数组 | 修改后的联系人 |
| `delete_contact` | `name`：现有唯一姓名 | 被删除的联系人 |

联系人对象字段：`name`（必填）、`gender`、`numbers`、`addresses`、`emails`、`tags`。
数组字段都是字符串数组。

`update_contact`、`add_tags`、`delete_contact` 按完整姓名定位联系人；如果同名联系人有多个，
会返回错误，需要先让用户消除歧义。

## 响应

执行成功：

```json
{
  "ok": true,
  "approved": true,
  "results": [
    { "op": "search_contacts", "ok": true, "data": [] }
  ]
}
```

某一步失败时，对应 result 的 `ok` 为 false 并带 `error`，其他步骤仍会报告各自结果。
缺少 token 返回 `401`，参数错误/未知操作返回 `400`。

## PowerShell 示例

```powershell
$api = Get-Content agent-api.json -Raw | ConvertFrom-Json
$headers = @{ "X-Agent-Token" = $api.token }
$body = @{
  operations = @(
    @{ op = "search_contacts"; arguments = @{ query = "张" } }
  )
} | ConvertTo-Json -Depth 8

Invoke-RestMethod -Uri $api.url -Method Post -Headers $headers `
  -ContentType "application/json" -Body $body
```

## 安全说明

- 只监听回环地址 `127.0.0.1`，不对局域网/公网开放；
- 每次启动生成新的随机 token，写入 `agent-api.json`（已加入 `.gitignore`）；
- 所有数据操作（包括查询）都需要用户在 JavaFX 弹窗中同意；
- 插件代码与 Agent 接口没有直接互调；Agent 只能操作上面列出的联系人操作；
- 如果不想开启接口，可以暂时删除或改造 `App.startAgentServer()`；后续也可以做成设置里的开关。
