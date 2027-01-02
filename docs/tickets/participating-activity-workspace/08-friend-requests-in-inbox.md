# 08: 好友申请进入消息收件箱

**What to build:** 收到好友申请的用户能在统一消息入口查看待处理申请、接受或拒绝，并能分别查看已读和处理状态；刷新列表本身不会自动把申请标为已读。

**Blocked by:** None (can start immediately)

**Status:** implemented

- [x] PENDING 好友申请为目标收件人产生 `FRIEND_REQUEST` 通知
- [x] 收件人可查看待处理申请并接受或拒绝，动作只影响本人有权处理的申请
- [x] `read_at` 与 `handled_at` 分开维护，列表拉取不自动已读
- [x] 接受/拒绝幂等，处理成功后在同一事务更新已读、处理状态和计数
- [x] 通知、处理 API、UI 和计数测试通过
