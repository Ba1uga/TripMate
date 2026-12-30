# TripMate 全栈实施计划与接口契约 v1

> 文档状态：首轮基线定稿。实现顺序按“一个页面 + 一组接口 + 一条验收链路”推进。

## 1. 当前工程基线

- 工程根目录：`D:\AAA_Mine\Projects\TripMate`
- 前端：Vue 3 + TypeScript + Vite；当前只有健康检查壳 `frontend/src/App.vue`。
- 后端：Java 21 + Spring Boot 4.2.1 + MyBatis-Plus + PostgreSQL + Flyway；当前已实现 `/api/health` 和 Actuator 健康检查。
- 数据库：正式 V1 Flyway 迁移已接入，包含用户、好友、群组、需求/偏好、地点、推荐、收藏/候选、讨论、投票、行程等业务表。
- 设计上下文：年轻、温暖、轻松、有趣、友好；同时支持旅行灵感发现与熟人小群体协作决策。

## 2. 交付方法

每个垂直切片必须同时交付：

1. 页面状态：加载、空状态、成功、校验错误、权限错误、网络错误。
2. REST 契约：路径、DTO、错误码、权限和版本冲突策略。
3. 后端链路：Controller → Service → Mapper/Repository → 数据库事务。
4. 前端链路：路由 → API client → 状态管理/组件 → 成功与错误反馈。
5. 验收：接口测试、跨用户/跨群权限测试、前端构建和手工页面验收。
6. 归档：完成结论写回项目档案；进行中进度以 `【进度】任务名｜` 记录。

## 3. 页面与功能路线图

| 批次 | 页面/功能 | 主要接口 | 完成标准 |
|---|---|---|---|
| P0-1 | 登录、注册、当前用户 | `/api/v1/auth/*`、`/api/v1/me` | 可注册/登录/刷新/退出；未认证业务请求返回统一 401 |
| P0-2 | 我的群组、创建群、群详情 | `/api/v1/groups`、`/api/v1/groups/{id}` | 建群、列表、详情、成员角色与资源权限可验证 |
| P0-3 | 好友与群邀请 | `/api/v1/friends`、`/api/v1/friend-requests/*`、`/api/v1/groups/{id}/invitations` | 好友接受后才能邀请；接受邀请原子入群；重复操作有明确冲突 |
| P0-4 | 公共出行需求 | `/api/v1/groups/{id}/demand` | 群主保存城市/起点/日期/时段/预算/参与成员；版本冲突可见 |
| P0-5 | 我的个人偏好 | `/api/v1/groups/{id}/preferences/me` | 预算、距离、时间、兴趣和饮食禁忌可保存；隐私字段只返回本人 |
| P0-6 | 地点与群体推荐 | `/api/v1/places`、`/api/v1/groups/{id}/recommendation-runs` | 先硬约束过滤，再计算平均+最低满意度与分歧度，保存运行快照和解释 |
| P0-7 | 候选池与收藏 | `/api/v1/groups/{id}/candidates`、`/api/v1/me/favorites` | 个人收藏与群候选分离；临时方案不等于最终共识 |
| P1-1 | 群内讨论 | `/api/v1/groups/{id}/messages` | HTTP 增量轮询，群外不可读写，clientMessageId 幂等 |
| P1-2 | 限时单选投票 | `/api/v1/groups/{id}/votes`、`/api/v1/votes/{id}/*` | 一人一票、截止生效、平局不擅自拍板 |
| P1-3 | 行程草稿与确认 | `/api/v1/groups/{id}/itinerary*` | item 时间顺序合法，所有当前成员确认后才生效 |
| P1-4 | AI 出行助手 | `/api/v1/groups/{id}/assistant/*` | Mock 适配层先跑通；只解释和建议，不替成员决策 |

## 4. 统一 API 约定

### 4.1 请求与响应

- Base URL：`/api/v1`。
- JSON：`application/json`；时间使用 ISO-8601；金额为 decimal 数值，字段名带 `PerPerson` 时表示人均。
- 认证头：`Authorization: Bearer <accessToken>`。注册、登录、刷新为公开接口，其他接口需认证。
- 成功响应：`{"code":"OK","message":"","data":{},"requestId":"..."}`。
- 列表响应：`{"items":[],"nextCursor":null,"hasMore":false}`。
- 写操作返回 `updatedAt` 与 `version`（有版本控制的资源）。重复创建邀请、投票、消息等写接口支持 `Idempotency-Key`。

### 4.2 统一错误

```json
{
  "code": "VALIDATION_ERROR",
  "message": "请求参数不合法",
  "fieldErrors": [{"field": "travelDate", "message": "日期不能早于今天"}],
  "requestId": "..."
}
```

错误码：`VALIDATION_ERROR`（400）、`UNAUTHORIZED`（401）、`FORBIDDEN`（403）、`NOT_FOUND`（404）、`CONFLICT`/`VERSION_CONFLICT`（409）、`EXPIRED`（410）、`HARD_CONSTRAINT_CONFLICT`（422）、`TOO_MANY_REQUESTS`（429）。

### 4.3 资源权限

- 角色只有 `OWNER`、`MEMBER`。
- 群内资源先校验 active membership，再校验操作权限。
- 个人预算、可用时间、饮食禁忌和逐人适配分数默认只返回本人；群内只返回聚合解释。
- 群关闭后保留历史只读，禁止新增邀请、投票和编辑。

## 5. P0 接口契约

### 5.1 认证与当前用户

| 方法 | 路径 | 请求 | 响应/验收 |
|---|---|---|---|
| POST | `/auth/register` | `username,password,nickname,avatarUrl?` | 创建用户并签发临时内存 access token；重复账号 409 |
| POST | `/auth/login` | `username,password` | 错误不泄露账号是否存在；成功签发临时内存 token |
| GET | `/me` | `Authorization: Bearer <token>` | 返回当前用户；无效/缺失 token 返回 401 |
| POST | `/auth/refresh` | `refreshToken` | 规划接口，待共享 token 存储切片实现 |
| POST | `/auth/logout` | `Authorization: Bearer <accessToken>`（可省略，幂等） | 撤销当前进程内 access token；重复调用返回成功 |
| PATCH | `/me` | `nickname,avatarUrl` | 规划接口，待个人资料切片实现；只更新本人资料 |

当前实现说明：注册与登录返回的是进程内存中的临时 access token，签发 8 小时后失效，不提供 refresh token。服务重启或多实例部署会使会话失效；生产部署前需切换到共享、带过期时间的 token 存储或 JWT，并补齐 refresh。

### 5.2 好友、群组与邀请

- 已实现：`GET /api/v1/friends`、`POST /api/v1/friend-requests`、`POST /api/v1/friend-requests/{id}/accept|reject`、`DELETE /api/v1/friend-requests/{id}`。
- 已实现群邀请：`POST /api/v1/groups/{groupId}/invitations`、`GET /api/v1/group-invitations`、`POST /api/v1/group-invitations/{id}/accept|reject|cancel`。邀请只允许已接受好友；接受时事务复核并写入/恢复成员记录。
- 规划待实现：群组成员查询/编辑/退出/转让/关闭等扩展接口。
- `POST /groups`：`{name,targetCity,travelDate}`；创建者成为 OWNER。
- `GET /groups`、`GET /groups/{groupId}`、`GET /groups/{groupId}/members`：仅当前用户所在群可读。
- `PATCH /groups/{groupId}`：仅 OWNER；`DELETE /groups/{groupId}/members/{userId}`：OWNER 移除 MEMBER。
- `POST /groups/{groupId}/transfer-owner`：`{newOwnerId}`；事务内切换唯一 OWNER。
- `POST /groups/{groupId}/leave`：MEMBER 可退出；OWNER 必须先转让。
- `POST /groups/{groupId}/close`：仅 OWNER；关闭后历史只读。
- `POST /groups/{groupId}/invitations`：邀请人须为 OWNER/MEMBER，被邀请人须为已接受好友且不在群内。
- `GET /group-invitations`、`POST /group-invitations/{id}/accept|reject|cancel`：接受时事务复核并写入/恢复成员记录；并发接受只允许一次。

### 5.3 需求与偏好

- 已实现 `GET|PUT /api/v1/groups/{groupId}/demand`：群 active member 可读、仅 OWNER 写；PUT 用 version 乐观锁，校验 `participantIds[]` 都是当前 active member，并在 `group_demand_participants` 保存选择快照。
- 已实现 `GET|PUT /api/v1/groups/{groupId}/preferences/me`：仅当前用户读取/写入自己的预算、距离、时间、兴趣、室内外、消费、氛围、餐饮、禁忌等字段；不提供他人明细读取接口。
- 规划待实现 `GET /api/v1/groups/{groupId}/preferences/summary`：仅返回已填写比例、聚合标签和冲突类别，不返回他人预算/禁忌/可用时间/逐人分数。

### 5.4 地点、推荐与候选池

- `GET /places?city=&lat=&lng=&radiusKm=&category=&cursor=`：仅经核验种子 POI；距离按本次群组起点派生。
- `POST /groups/{groupId}/recommendation-runs`：可传 `participantIds[]`、`demandVersion`、`topK`；必须保存需求版本、成员 ID 快照和算法参数版本。
- `GET /recommendation-runs/{runId}`、`GET /recommendation-runs/{runId}/candidates`：仅群 active member；成员逐人分数默认仅本人可见。
- 推荐计算：硬约束先过滤；`S=0.5*平均适配度+0.5*最低适配度`；`D'=2*总体标准差`；`Score=0.7*S-0.3*D'`。无可行地点返回 422 和冲突类别，不自动放宽条件。
- `GET|POST /groups/{groupId}/candidates`、`PATCH|DELETE /groups/{groupId}/candidates/{candidateId}`：群候选与个人收藏分离；已被投票/行程引用的候选只归档。
- `GET|POST|DELETE /me/favorites*`：只影响本人收藏。

## 6. P1 接口契约摘要

- 讨论：`GET/POST /groups/{groupId}/messages`，使用 `after` 增量游标和 `clientMessageId` 幂等。
- 投票：`POST /groups/{groupId}/votes` 创建限时单选；`POST /votes/{voteId}/ballot` 一人一票；截止后 410；平局返回平局。
- 行程：`POST/GET/PATCH /groups/{groupId}/itinerary`、`POST/PATCH/DELETE /groups/{groupId}/itinerary/items`、`POST /groups/{groupId}/itinerary/confirm`；全体 active member 确认后才变为 `CONFIRMED`。
- AI：`POST /groups/{groupId}/assistant/messages`；后端通过 `AiAssistantService` 隔离 Mock 与真实模型，回答必须带来源或明确无法确认。

## 7. 首轮验收清单

- 后端：`mvn -q clean -DskipTests package`；健康接口；统一错误格式；跨用户/跨群 401/403/404；关键写操作事务和版本冲突测试。当前 `ApiResponse` 尚未满足本节定义的 requestId 与分页 envelope，需在最终 QA 中统一或显式调整契约。
- 前端：`pnpm install --ignore-scripts`、`pnpm run build`；认证页真实调用接口；路由守卫、loading/empty/error 状态；桌面与窄屏检查。
- 推荐：硬约束一票否决、平均+最低满意度、分歧惩罚、无可行结果解释和隐私裁剪必须有测试。
- 每个切片完成后再进入下一页，保留可运行主干，不把 P1 扩展提前到 P0 闭环之前。

## 8. TripMate 工作台预览迁移记录（2026-12-29）

- 已将工作区预览 `tripmate-hq-preview.html` 迁入 `frontend/src`，工作台拆为页面、侧栏、顶栏、旅程摘要、待办队列、同行者、动态和提示组件；领域类型、工作台状态 composable、API 适配器与样式分别维护。
- `frontend/src/App.vue` 默认展示工作台，`#/auth` 展示现有认证页；hash 变化会即时切换页面。品牌图位于 `frontend/public/assets/tripmate-logo.png`。
- 工作台数据由 `frontend/src/services/workbenchApi.ts` 提供。默认 mock 模式开启；设 `VITE_WORKBENCH_MOCK=false` 才调用预留的 `GET /api/v1/workbench/summary` 和 `POST /api/v1/workbench/actions/{id}`。这两个工作台接口当前未在后端实现，接入前需按真实好友申请、群邀请与活动更新资源分别定稿请求/响应 DTO、权限及错误语义，不能把原型请求视为已联调。
- API envelope 使用现有 `{code: 0, message, data}` 成功约定。当前原型的接受/拒绝统一走工作台 action 适配层，后端实现时应映射到现有好友请求/群邀请接口，并只在服务成功后更新待办状态。
- 验证：在 `frontend` 目录运行 `pnpm run build`，`vue-tsc --noEmit` 与 Vite production build 均通过；产物生成于 `frontend/dist`。尚未完成真实后端工作台接口联调与浏览器视觉验收。
