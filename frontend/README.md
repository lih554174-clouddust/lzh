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

租约目前提供查询与详情，不替用户执行确认签约、续约和退租操作。本周已修复看房预约归属校验及取消状态流转。租约等其他对象权限仍需专项检查，不因预约测试通过而认定整个后端鉴权完备。

## 验证与证据

第一周模拟证据保留在 evidence/。2026-12-04真实联调证据在 [evidence/week2/README.md](evidence/week2/README.md)：54次HTTP断言、7项预约单测及7项浏览器检查通过。验证码由测试脚本写入真实Redis，不代表阿里云短信发送通过；旧公网图片和完整租约业务仍有待验证项。

## 后端配置与启动

后端源码已纳入仓库，使用JDK 17或兼容版本及Maven。复制 web/web-app/src/main/resources/application.example.yml 为被Git忽略的application.yml，配置MySQL、Redis和短信服务；设置LEASE_JWT_SECRET环境变量（至少32字节）。本地测试辅助启动脚本从被忽略的配置读取lease.jwt-secret，并注入子进程环境。

在仓库根执行 mvn -pl web/web-app -am package，随后 java -jar web/web-app/target/web-app-1.0-SNAPSHOT.jar。原短信测试默认禁用，需要显式设置RUN_SMS_TEST=true及SMS_TEST_PHONE才运行。管理端默认8080，需要另行准备自己的连接及MinIO配置；本轮未进行管理端验收。

真实回归脚本：tests/live-api.py、tests/run-browser.py。测试脚本依赖Python requests、redis、PyYAML；浏览器依赖Playwright及Chrome。详情见本周证据说明。本地配置、密码及运行日志禁止加入提交。
