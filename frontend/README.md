# 尚庭公寓租客端

Vue 3 + Vite + Element Plus，直接对接现有 `web-app` 的 `/app` 接口。源代码中的 8081 为默认租客端服务端口，8080 是管理端，不能混用。

## 启动

在 PowerShell 执行：

```powershell
Set-Location -LiteralPath 'D:\尚庭公寓\4.代码\lease\lease\frontend'
npm.cmd ci
npm.cmd run dev
```

浏览器打开 http://127.0.0.1:5173 。先在 IDEA 中运行租客端 `web-app` 启动类，并确认 MySQL、Redis、短信服务及图片存储配置可用。无需运行管理端即可使用本前端。

后端不在本机时，将 `.env.example` 复制为 `.env.local`，修改 `LEASE_API_TARGET` 后重启 Vite。开发代理保留 `/app` 路径。`npm.cmd run build` 输出 `dist`；正式部署需由 Web 服务器将 `/app/` 转发到租客端后端，Vite 开发代理不随静态构建部署。

## 已实现页面与接口

|页面|接口|
|---|---|
|短信登录|GET /app/login/getCode；POST /app/login；GET /app/info|
|区域筛选|GET /app/region/province/list；city/listByProvinceId；district/listByCityId|
|房源列表|GET /app/room/pageItem；GET /app/payment/list|
|房间详情|GET /app/room/getDetailById|
|预约创建、取消|POST /app/appointment/saveOrUpdate|
|预约列表、详情|GET /app/appointment/listItem；getDetailById|
|租约列表、详情|GET /app/agreement/listItem；getDetailById|
|浏览记录|GET /app/history/pageItem|

请求携带 `access-token`，读取 `{code,message,data}`，分页读取 `records/total`。登录令牌保存在 sessionStorage；退出清理当前浏览器会话，后端没有退出令牌失效接口，因此不宣称服务端令牌已撤销。登录失效业务码 501/601/602 会清理会话并弹出登录框。

预约按后端实体提交 `apartmentId`、`name`、`phone`、`appointmentTime`、`additionalInfo`、`appointmentStatus`，不从客户端指定 userId。日期使用 `yyyy-MM-dd HH:mm:ss`。取消前先查询详情核对状态。房间面积等信息从属性列表读取，不假定 RoomInfo 存在 area 字段。

租约目前提供查询与详情，不替用户执行确认签约、续约和退租操作。现有后端部分按 ID 读取/更新接口未显式校验记录归属，正式使用前应在服务端补齐对象级鉴权，不能依靠前端隐藏按钮保证权限。

## 验证与证据

`npm.cmd run build` 通过。浏览器验证使用 Playwright 拦截请求返回与 Java VO 对齐的模拟数据，覆盖登录、token 请求头、租金校验、筛选参数、房间详情、预约提交和取消、租约查询、历史、空结果、服务错误和过期会话、390px 手机布局。模拟数据仅存在测试脚本，生产页面不会在服务失败时伪造房源。

`evidence/frontend-ui-test-results.json` 为测试记录，`*-mock.png` 明确为模拟接口截图，`frontend-home-desktop.png` 为实际未登录页面。当前后端 8081 未启动，未执行真实短信发送、数据库写入或端到端服务联调；性能指标尚未实测。

## Git 提交前

当前原始项目没有 `.git`，因此没有历史提交或远程地址。不要把下载的源码包当作已有 Git 仓库。建议首先只提交本目录和根 `.gitignore`。现有后端包含本地连接配置以及硬编码 JWT 密钥；提交完整后端前需将凭据改为环境变量并复核。根忽略规则已排除本地 application.yml、.env、node_modules、target、dist 和 IDE 文件。
