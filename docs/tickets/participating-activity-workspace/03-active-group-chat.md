# 03: ACTIVE 活动群聊

**What to build:** 进行中的活动成员可以查看活动讨论并发送群聊消息；网络失败时内容可恢复重试，非成员和已解散活动不能写入讨论。

**Blocked by:** 01: 参与活动列表与 ACTIVE 详情读取

**Status:** implemented-on-feature-branch

- [x] 当前成员可读取 ACTIVE 活动讨论消息并发送新消息
- [x] 非成员不能读写活动讨论，DISSOLVED 活动拒绝新增消息
- [x] 发送失败时保留失败消息，支持内联错误、重试、编辑后发送和移除
- [x] 重试复用原 `clientMessageId`；失败项按用户与活动写入 `sessionStorage`，刷新后恢复且不自动重发
- [x] 重复请求不会产生重复讨论消息
- [x] API、群聊 UI、权限和幂等测试通过

## 已确认交互边界

- 参与活动详情仅在 `ACTIVE` 且当前用户仍为成员时显示 composer；`DISSOLVED` 或失去成员资格时保留历史并只读。
- 失败项持续显示在讨论区附近；仅网络中断、超时和暂时性服务错误显示“重试”，确定性错误保留原因并只提供编辑/移除。
- 手动重试沿用原文和原 `clientMessageId`；编辑后发送作为新请求，旧失败项在新内容成功后才清理。
- 重试成功以服务端消息为准并刷新列表；成功或移除后清理对应 `sessionStorage` 记录。

## 验证记录

- 前端：`pnpm exec vitest run --pool=threads --maxWorkers=1`（6 files / 41 tests passed）；`pnpm run build`（`vue-tsc --noEmit` + Vite build passed）。
- 后端：`mvn -q -Dtest=DiscussionServiceTest,DiscussionControllerTest test`（9 tests passed）。
- `git diff --check` passed on `feature/participating-active-group-chat`。
