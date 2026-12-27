# TripMate 邮箱验证码配置

## 当前范围

当前只支持邮箱验证码，手机验证码接口暂不开放。验证码用途包括 `login`、`signup`、`reset`。

## 真实 SMTP 配置

请在启动 API 前通过环境变量配置，不要把密码提交到 Git：

```text
TRIPMATE_MAIL_ENABLED=true
TRIPMATE_MAIL_FROM=你的发件邮箱
SPRING_MAIL_HOST=smtp.example.com
SPRING_MAIL_PORT=587
SPRING_MAIL_USERNAME=你的SMTP用户名
SPRING_MAIL_PASSWORD=邮箱授权码或应用专用密码
SPRING_MAIL_PROPERTIES_MAIL_SMTP_AUTH=true
SPRING_MAIL_PROPERTIES_MAIL_SMTP_STARTTLS_ENABLE=true
```

启动后，在认证页输入邮箱并点击“获取验证码”，验证码会进入该邮箱的收件箱/垃圾邮件箱。后端成功发送后不会在 API 响应中返回验证码。

## 开发查看方式

没有 SMTP 时可以显式启用本地开发投递：

```text
TRIPMATE_MAIL_ENABLED=false
TRIPMATE_CODE_DIR=D:\\tripmate-codes
```

每次发送会在该目录生成一个 JSON 文件，开发者可从文件中查看验证码。该模式仅用于本地开发，不能用于生产；目录必须限制访问并定期清理。

## 安全约束

- 当前仅接受合法邮箱地址，手机号码会返回 `INVALID_EMAIL`。
- 同一邮箱+用途 60 秒内不能重复发送。
- 验证码 5 分钟过期，错误尝试达到 5 次后失效。
- 验证码成功校验后立即消费，不能重复使用。
- 未配置 SMTP 时不会假装发送成功，接口返回 `CODE_CHANNEL_UNAVAILABLE`。
- 不要把 SMTP 密码、授权码或验证码提交到仓库、聊天记录或日志。

## 后续计划

生产环境还应将验证码和会话迁移到 Redis/数据库，增加按 IP 与账号的分布式限流、哈希存储、审计日志和统一会话撤销；手机验证码另行设计，不在当前迭代实现。
