# 前端运行与验收

## 环境
- Windows 10/11；Node.js 20.19+ 或 22.12+（Vite 8 要求）；pnpm 10+。
- 浏览器访问前端开发服务。前后端需分别运行。

## 安装依赖（首次或 lockfile 更新后）
在 PowerShell 执行：
```powershell
Set-Location 'D:\Java后端项目\activity-platform\frontend'
pnpm install
```
若 `pnpm` 未识别，需先安装 Node.js LTS，再执行 `corepack enable`；若 Corepack 不可用，执行 `npm install --global pnpm`，重新打开 PowerShell。

## 启动后端
在另一 PowerShell 窗口：
```powershell
Set-Location 'D:\Java后端项目\activity-platform'
./mvnw.cmd spring-boot:run
```
当前项目若没有 `mvnw.cmd`，使用已安装 Maven：`mvn spring-boot:run`。后端配置 MySQL 后监听 `localhost:8080`。

## 启动前端
在前端目录 PowerShell 执行：
```powershell
Set-Location 'D:\Java后端项目\activity-platform\frontend'
pnpm dev
```
浏览器打开 Vite 输出的地址（默认 `http://localhost:5173`）。不要直接双击 `index.html`；关闭运行 dev 命令的终端会停止服务。前端 `/api` 请求由 Vite 代理到 `http://localhost:8080`。

也可以使用项目本地 Vite CLI：`./node_modules/.bin/vite.cmd --host 127.0.0.1`。

## 生产构建
```powershell
Set-Location 'D:\Java后端项目\activity-platform\frontend'
pnpm build
```
静态产物在 `frontend/dist`。部署到 Nginx 时将 `dist` 作为站点根目录，配置 SPA 回退到 `/index.html`，并把 `/api/` 代理到 Spring Boot 服务；生产 API 代理尚未配置在仓库中。

## 页面
- `#/discover` 活动发现、分类筛选、关键词搜索、分页。
- `#/activity` 活动详情及报名。
- 登录/注册弹窗。
- `#/profile` 个人资料；`#/my-activities` 发起活动管理；`#/my-registrations` 报名历史。
- 管理员 `#/admin`：审核、分类和用户管理。
