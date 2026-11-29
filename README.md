# LiteBlog

一个前后端分离的个人博客系统，同时是一个**完整走过标准开发流程的教学项目**：
从第 0 步的需求设计文档，到基建、业务迭代、测试、文档、容器化部署，共 10 个阶段逐步推进。

支持访客浏览文章，注册用户发布/编辑文章、打标签、评论、点赞，头像上传，全部接口有 Swagger 文档与三层自动化测试覆盖。

## 功能一览

- **认证**：注册 / 登录（BCrypt 密码加密 + JWT），拦截器统一鉴权，公开 GET 可选认证
- **文章**：发布 / 编辑 / 删除（仅作者）、草稿、分页列表、详情、全文关键词搜索
- **标签**：文章多标签、标签云（含各标签文章数）
- **评论**：发表 / 删除（作者或文章主人可删）、分页
- **点赞**：幂等点赞 / 取消（数据库联合主键兜底），Redis Set 缓存计数，宕机自动降级查库
- **用户**：当前用户信息、头像上传（UUID 文件名 + 扩展名白名单 + 静态资源映射）
- **前端**：登录注册 / 文章列表 / 详情（点赞、评论）/ 写作页，路由守卫 + axios 拦截器

## 技术栈

| 层次 | 技术 |
|---|---|
| 后端 | Spring Boot 4.0 · Java 25 · MyBatis · MySQL 8 |
| 认证 | JWT + BCrypt（手写拦截器，不引入整套 Security） |
| 缓存 | Redis（Cache-Aside、防穿透/雪崩、优雅降级） |
| 分页 | PageHelper（手动注册拦截器，适配 Boot 4） |
| 文档 | SpringDoc OpenAPI 3（Swagger UI，带 JWT 授权调试） |
| 前端 | Vue 3 · Vite · Vue Router · Axios |
| 测试 | JUnit 5 · Mockito · `@WebMvcTest` 切片测试 · Testcontainers 集成测试 |
| 部署 | Docker（多阶段构建）· Docker Compose · logback 滚动日志 · 多环境配置 |

## 快速开始

### 方式一：Docker Compose 一键启动（推荐）

前置条件：安装 [Docker Desktop](https://www.docker.com/products/docker-desktop/)。

```bash
# 1. 生成密钥文件（.env 不进版本库）
#    Linux/macOS/Git Bash:
echo "DB_PASSWORD=root1234" > .env
echo "JWT_SECRET=$(openssl rand -hex 32)" >> .env

# 2. 构建并启动 mysql + redis + app 三个容器
docker compose up -d --build

# 3. 查看状态（等 mysql 变为 healthy）
docker compose ps
```

启动后：
- 应用：<http://localhost:8080/api/health>
- Swagger 文档：<http://localhost:8080/swagger-ui.html>

数据库表结构由 `sql/schema.sql` 挂载到 MySQL 初始化目录，**首次启动自动建表**。

> 注：compose 中 MySQL 的宿主机端口映射为 **3307**（避免与本机 MySQL 冲突）；
> 容器之间走 compose 内部网络互访，不受影响。

### 方式二：本地开发模式

前置条件：JDK 25、Maven、MySQL 8、Redis、Node.js 18+。

```bash
# 1. 建库建表（mysql 客户端注意加 utf8mb4，否则中文注释乱码）
mysql -uroot -p --default-character-set=utf8mb4 < sql/schema.sql

# 2. 复制本地配置模板并填入你的数据库密码 / JWT 密钥
cp application-local.example.yaml application-local.yaml

# 3. 启动后端（任意方式）
mvn spring-boot:run
# 或 IDEA 直接运行 BlogApplication

# 4. 启动前端
cd frontend
npm install
npm run dev
```

启动后访问前端：<http://localhost:5173>（Vite 已配置 `/api` 代理到 8080）。

## 测试

```bash
mvn test
```

58 个测试覆盖三层（测试金字塔）：

| 层次 | 数量 | 职责 |
|---|---|---|
| 单元测试（Mockito） | 46 | 业务规则：权限、事务、缓存降级、幂等 |
| 切片测试（@WebMvcTest） | 11 | 路由 / 参数绑定 / 校验 / 异常翻译链路 |
| 集成测试（Testcontainers） | 1 | 真实 MySQL 容器跑注册→登录→发文章全链路 |

> 集成测试需要 Docker；无 Docker 环境时自动跳过，不影响其余测试。

## 目录结构

```
├── sql/schema.sql              # 建表脚本（compose 挂载自动初始化）
├── Dockerfile                  # 多阶段构建（构建/运行分离，非 root 运行）
├── docker-compose.yml          # mysql + redis + app 编排
├── docs/                       # 设计文档与复盘
├── frontend/                   # Vue 3 前端
│   └── src/
│       ├── api/                # axios 封装：自动带 token、统一拆 Result 信封
│       ├── composables/        # 登录状态（reactive 单例）
│       ├── router/             # 路由与守卫
│       └── views/              # 5 个页面
└── src/main/java/com/example/blog
    ├── common/                 # 统一返回 Result<T>、错误码、分页
    ├── exception/              # 业务异常 + 全局异常处理器
    ├── controller/             # 接口层（12 个 REST 接口）
    ├── service/                # 业务逻辑与事务边界
    ├── mapper/                 # 数据访问（MyBatis 接口 + XML）
    ├── entity/                 # 数据库实体
    ├── dto/                    # 请求 / 响应对象
    ├── interceptor/            # 登录拦截器（公开路径可选认证）
    ├── config/                 # WebMvc / OpenAPI / MyBatis 插件等配置
    └── util/                   # JwtUtil、UserContext (ThreadLocal)
```

## 文档

- [项目路线图与进度](docs/PROJECT_PLAN.md) —— 10 步迭代的设计、决策与验证记录
- [全流程复盘](docs/PROJECT_REVIEW.md) —— 核心决策、踩坑记录、遗留优化项
- [注解复盘](docs/ANNOTATIONS_REVIEW.md) · [Stream 复盘](docs/STREAM_REVIEW.md)

## 接口约定

- 统一返回信封：`{ "code": 0, "message": "ok", "data": ... }`，非 0 即业务失败
- 认证：`Authorization: Bearer <token>`
- 错误语义分层：401 未登录（拦截器）→ 404 不存在 → 403 无权限（草稿对陌生人返回 404 不泄露存在性）
- 客户端错误（坏 JSON、坏参数、不存在的路径）一律 4xx，500 只留给真正的服务器故障

## 提交约定

提交信息遵循 [Conventional Commits](https://www.conventionalcommits.org/)：
`feat` / `fix` / `docs` / `refactor` / `test` / `chore`。
