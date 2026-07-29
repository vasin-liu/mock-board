---
status: complete
phase: 10-extended-faults
source:
  - 10-01-SUMMARY.md
  - 10-02-SUMMARY.md
  - 10-03-SUMMARY.md
  - 10-04-SUMMARY.md
  - 10-05-SUMMARY.md
  - 10-06-SUMMARY.md
started: 2026-07-23T03:36:00Z
updated: 2026-07-23T05:58:00Z
---

## Current Test

[testing complete]

## Tests

### 1. Fault type Select and help
expected: Open 新建/编辑接口 → 响应配置. 「故障类型」shows 无/超时/连接重置/畸形; default 无; help under Select is「不注入扩展故障；响应按下方状态码与 Body 正常返回（可叠加延迟）。」; switching modes updates help immediately (not tooltip-only).
result: pass

### 2. Warning Alert when extended fault selected
expected: With 故障类型=超时/连接重置/畸形, warning Alert appears (non-dismissible) with「当前已启用扩展故障：保存后 Mock 面不会写出下方的状态码、Header 与 Body（字段仍可编辑，切回「无」后生效）。」; status/body stay editable; 无 hides Alert.
result: pass

### 3. Timeout style and delay required
expected: 故障类型→超时 shows 「超时方式」断连/网关 504 (default 断连). Clear delay then 保存 is blocked with「超时故障必须设置响应延迟」.
result: pass

### 4. Gateway timeout live (UI → Mock plane)
expected: Save 超时+网关 504+delay (e.g. 500ms). Call mock path → after delay HTTP 504, body contains gateway timeout; form status/body below Alert are NOT returned.
result: pass

### 5. Connection reset live
expected: Save 连接重置 (optional small delay). Call mock path → client sees connection reset / abrupt disconnect (not a normal HTTP body). Differs from 超时→断连.
result: pass

### 6. Malformed invalid JSON live
expected: Save JSON body + 畸形→无效 JSON. Call mock → HTTP 200 JSON Content-Type but corrupted body (first char broken); not template/script rendered.
result: pass

### 7. Sidebar fault Tags
expected: Branch sidebar shows fault Tag 超时(magenta)/连接重置(red)/畸形(purple) after 默认 and before 延迟 Tag; orange delay Tag still shows alongside when delay set.
result: pass

### 8. Copy branch inherits fault
expected: 复制分支 from a branch with faultMode (+ timeoutStyle/malformedPreset/delay) inherits the same fault fields; Tags/help match source.
result: pass

### 9. LIVE-01 edit faultMode takes effect
expected: Normal 200 endpoint → edit to 超时+网关 504+delay → save → next mock call (no restart) returns 504 gateway timeout.
result: pass

### 10. Call log extended-fault attribution
expected: After a matched extended-fault call, 调用日志 row shows attribution/summary indicating extended fault kind (e.g. 扩展故障 + timeout/gateway), not empty.
result: pass

## Summary

total: 10
passed: 10
issues: 0
pending: 0
skipped: 0
blocked: 0

## Gaps

[none yet]
