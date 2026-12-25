Set-Location $PSScriptRoot

chcp 65001 | Out-Null
[Console]::InputEncoding = New-Object System.Text.UTF8Encoding
[Console]::OutputEncoding = New-Object System.Text.UTF8Encoding
$OutputEncoding = New-Object System.Text.UTF8Encoding

$env:JAVA_TOOL_OPTIONS = "-Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8"

.\mvnw.cmd -pl arayuz javafx:run
