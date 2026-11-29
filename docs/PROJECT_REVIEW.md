# LiteBlog 全流程复盘

> 从一个空的 demo 工程到一个前后端完整、可容器化部署的博客系统，共 10 步。
> 本文回顾每一步做了什么、为什么这么做，以及留给未来的优化清单。

---

## 一、路线回顾（每步一句话 + 核心收获）

| 步 | 内容 | 核心收获 |
|---|------|---------|
| 0 | 设计文档先行 | 先想清楚做什么再动手，路线图让每步迭代有边界 |
| 1 | 工程骨架与规范 | 统一返回 `Result<T>`、全局异常处理器、约定式提交——横切基建先于业务 |
| 2 | 数据库落库 | 6 张表 + utf8mb4；物理外键换级联删除的取舍；Mapper 接口 + XML 分离 |
| 3 | 用户模块 | BCrypt 加密、JWT 无状态认证、拦截器白名单模式、ThreadLocal 传递身份 |
| 4 | 文章模块 | RESTful 语义、401/404/403 权限模型（草稿对陌生人 404 防存在性泄露）、PageHelper 分页 |
| 5 | 评论与标签 | 多对多 article_tag、`@Transactional` 事务边界、N+1 问题批量修复（IN + 内存分组） |
| 6 | 点赞与 Redis | Cache-Aside 四模式（旁路缓存/先库后缓存/空 Set 防穿透/TTL 随机偏移防雪崩）、`redisCall` 优雅降级 |
| 7 | 头像上传 | multipart、UUID 文件名三防线（穿越/覆盖/白名单）、静态资源显式映射 |
| 8 | 接口文档与测试 | SpringDoc 3.x（Boot 4 专用线）、测试金字塔、`@WebMvcTest` 切片测试顺手挖出坏 JSON 返 500 的 bug |
| 9 | 简易前端 | Vue 3 + axios 拦截器与后端协议镜像对称、CORS 与 dev proxy 双方案、token 存储取舍 |
| 10 | 部署收尾 | logback 滚动策略、多环境配置（密钥只走环境变量）、多阶段 Dockerfile、Testcontainers 集成测试 |

## 二、贯穿全项目的核心决策（值得复用的经验）

1. **统一返回信封 + 全局异常处理器**（第 1 步定，第 9 步前端受益）：
   协议统一让前后端各自的"统一处理"都有唯一挂载点。它是整个项目复用率最高的抽象。
2. **权限模型三层化**：401 拦截器管 → 404 存在性管 → 403 归属管。
   判定顺序不可乱（先 404 再 403），否则泄露资源存在性。
3. **数据结构决定业务上限**：点赞用 Set 而非 String 计数器，就是为了 `SISMEMBER` 能回答"谁赞过"。
4. **缓存是加速器不是依赖**：`redisCall` 降级 + MySQL 兜底，Redis 宕机系统变慢不变坏（实测验证）。
5. **安全是默认值不是附加项**：UUID 文件名、扩展名白名单、拦截器默认全拦白名单放行、
   密钥只走环境变量——每个环节都按"犯错成本最小"设计默认值。
6. **测试金字塔按投入比例排布**：40+ 单元测试（毫秒级）→ 11 个切片测试（秒级）→ 1 个全链路集成测试（分钟级、无 Docker 跳过）。

## 三、途中踩过的坑（真实排障记录）

- Boot 4 的多处包名/构件名变更：`@WebMvcTest` 迁包、`TestRestTemplate` 拆模块、
  父 POM 不再托管 Testcontainers 版本（需自行导入 BOM，且 2.x 改了构件名）
- PageHelper 无 Boot 4 starter，手动注册 PageInterceptor Bean
- MyBatis 构造器自动映射 vs 全 final VO：加字段后构造器 11 参对不上 10 列 SQL → 改可变 POJO
- 公开 GET 直接跳过拦截器导致"作者看自己草稿 404"→ 改为可选认证
- 注册接口只返回 UserVO 不签发 token，前端注册后需再登录
- 编码问题：mysql 客户端须 `--default-character-set=utf8mb4`
- 切片测试发现坏 JSON 走兜底返 500 → 补 `HttpMessageNotReadableException` 处理器返回 400

## 四、遗留优化项（生产化路线图）

按投入产出排序：

1. **JWT 注销与刷新**：当前 token 到期前无法作废。加 Redis 黑名单（logout 写入、拦截器校验）
   或改双 token（access 短 + refresh 长）。
2. **头像上云**：`FileStorageService` 抽接口，实现类换 OSS/S3，业务代码零改动（接口化时机到了）。
3. **Markdown 渲染**：正文目前是纯文本 `pre` 展示；引入 marked + 前端 XSS 消毒（DOMPurify）。
4. **评论楼中楼**：加 parent_id 自关联，一次查询内存组树（复用 N+1 修复的分组思路）。
5. **CI/CD**：GitHub Actions 跑 `mvn test`（含装 Docker 后自动生效的集成测试）+ 镜像构建推送。
6. **可观测性**：Actuator + Prometheus 指标、请求链路 traceId（MDC 打进 logback 格式）。
7. **接口限流**：登录/注册加 Redis 滑动窗口限流，防暴力破解。
8. **前端工程化**：组件拆分、Pinia 状态库、TypeScript、路由懒加载已做、虚拟列表（长评论页）。
9. **ZSet 热点榜**：浏览量写 ZSet，`reverseRange` 取 Top 10（第 6 步铺好的能力）。
10. **数据库迁移工具**：Flyway 管理表结构版本，告别"手动跑 schema.sql"。

## 五、数字一览

- 后端：40+ 文件，12 个 REST 接口，6 张表
- 测试：58 个（57 常规 + 1 个 Docker 条件集成测试），三层金字塔
- 前端：14 个源文件，5 个页面，Node 26 + Vite 8 构建
- 提交：Conventional Commits 规范，每步一至多笔可回溯
