# CSV 格式插件示例

这是一个完整可用的 CSV 导入/导出格式插件，同时演示如何实现
`com.main.api.ContactFormat`。

## 构建

先构建主项目（`mvn package`），然后在项目根目录打开 PowerShell：

```powershell
$out = "plugin-example/build"
New-Item -ItemType Directory -Force "$out/classes" | Out-Null

javac -encoding UTF-8 -cp "target/jonck-1.0-SNAPSHOT.jar" `
  -d "$out/classes" `
  "plugin-example/src/com/example/csv/CsvContactFormat.java"

Copy-Item -Recurse "plugin-example/src/META-INF" "$out/classes/"

jar --create --file "$out/csv-demo.jar" -C "$out/classes" .

New-Item -ItemType Directory -Force "plugins" | Out-Null
Copy-Item "$out/csv-demo.jar" "plugins/csv-demo.jar"
```

重启 Conck 后：

- 导出下拉栏会多出 **CSV (.csv)**；
- 导入文件选择器会多出 CSV 过滤器；
- CSV 表头：`name,gender,numbers,addresses,emails,tags`；
- 电话、地址、邮箱、标签是多值字段，在单元格内用**换行**分隔；
- 单元格按 RFC 4180 处理逗号、双引号和换行（必要时自动加双引号）；
- 值内的反斜杠写作 `\\`，换行写作 `\n`，可以和字段分隔换行区分；
- 导出带 UTF-8 BOM，便于 Excel 正确显示中文；
- 导入时支持中英文表头（如 姓名/name、电话/numbers、地址/addresses、邮箱/emails、标签/tags），
  但需要包含姓名列，其余列可缺省；
- 一个联系人一行，不再把多个联系人字段丢掉。

更完整的插件说明见 [`../plugins/README.md`](../plugins/README.md)。
