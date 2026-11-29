# 多阶段构建：构建环境和运行环境分离。
#
# 第一阶段（build）：带 Maven 的完整 JDK，负责把源码打成 jar。
# 第二阶段（runtime）：只带 JRE，拷入构建产物。好处是最终镜像小得多——
# Maven、源码、依赖缓存都不进最终镜像，攻击面和拉取时间一起缩小。
#
# 构建：docker build -t liteblog .
# Dockerfile 里没有数据库密码等任何秘密，秘密全部由 docker-compose 的
# environment 注入——镜像可以随便分发，这才是安全的分发方式

# ---------- 构建阶段 ----------
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /app

# 先只拷 pom.xml 下载依赖：Docker 的分层缓存按指令变化失效，
# 依赖不变时这一层直接命中缓存，改代码重新构建只花编译的十几秒
COPY pom.xml .
RUN mvn dependency:go-offline -B -q

# 再拷源码做真正的编译打包
COPY src ./src
RUN mvn package -DskipTests -B -q

# ---------- 运行阶段 ----------
FROM eclipse-temurin:25-jre
WORKDIR /app

# Spring Boot 分层解包 + COPY 层：依赖层不变时镜像增量极小（进阶优化，先留注释）
# RUN java -Djarmode=tools -jar app.jar extract --layers
COPY --from=build /app/target/liteblog-0.0.1-SNAPSHOT.jar app.jar

# 容器里以非 root 运行是安全基线：即使应用被打穿，损失也限制在普通用户权限
RUN useradd -r appuser && chown -R appuser /app
USER appuser

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
