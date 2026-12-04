# 第二周真实联调（2026-12-04）

链路：浏览器 / HTTP → Vite 5173 → Spring Boot 8081 → MySQL、Redis；图片直接读取 MinIO。

- `live-api-results.json`：54次真实HTTP断言，包含33次分页请求（3次预热、30次计时）。
- `live-browser-results.json`：7项真实浏览器检查，无请求拦截、无模拟业务响应。
- `appointment-unit-tests.txt`：7项预约权限与状态单元测试通过。
- `live-rooms.png`、`live-detail.png`、`live-mobile.png`：本周真实页面截图。

测试手机号19900001135、19900001136为虚构测试标识。脚本准备120秒Redis验证码，实际经过登录服务、JWT和MySQL用户查询/注册；没有发送短信。因此短信供应商发送能力不在通过范围内。预约为标注week2-live-test的测试记录，执行后保持已取消状态用于复核。

数据库共有14间房、3个公寓，当前分页可查12间房。30次分页请求平均32.60ms，P95 47.89ms，仅代表当前小数据集及本地网络，不证明1000条性能指标。未进行优化前后对比、批量操作或SQL条数性能统计。

列表首屏3张本地MinIO图片正常；另6张引用旧公网地址未加载，需要原始资源迁移。租约列表为真实查询，但测试账户无租约，不宣称签约、续约、退租或租约详情端到端通过。管理端仅纳入源码，不属于本轮租客端联调范围。

本周修复：预约归属鉴权、取消状态条件更新、预约服务端输入校验；租客未登录错误码修正为501；JWT签名密钥改从环境变量读取；原短信测试改为显式开关执行，避免普通测试发送真实短信。

复现：配置本地application.yml及LEASE_JWT_SECRET（至少32字节），构建并启动web-app；frontend中执行npm ci与npm run dev。安装Python requests/redis/PyYAML后在仓库根运行python frontend/tests/live-api.py。浏览器脚本需要Playwright和Chrome，可通过PLAYWRIGHT_MODULE与CHROME_PATH指定现有安装路径。
