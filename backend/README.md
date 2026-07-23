# 医疗保险中心 Spring Boot 后端

## 技术栈

- Java 17
- Spring Boot 3.3
- Spring Web
- Spring JDBC
- MySQL 8
- Maven
- JWT token 鉴权

## 默认连接

```text
接口地址：http://localhost:3001
数据库：medical_insurance_center
MySQL 账号：root
MySQL 密码：123456
登录账号：admin
登录密码：admin123
```

配置可以通过环境变量覆盖：

```text
SERVER_PORT=3001
MYSQL_HOST=127.0.0.1
MYSQL_PORT=3306
MYSQL_DATABASE=medical_insurance_center
MYSQL_USER=root
MYSQL_PASSWORD=123456
JWT_SECRET=local-medical-insurance-secret
```

## 从零启动

1. 安装 JDK 17、Maven、MySQL 8。
2. 确认 MySQL 已启动，并创建账号或使用 `root / 123456`。
3. 在本目录执行：

```bash
mvn clean package -DskipTests
java -jar target/medical-insurance-springboot-1.0.0.jar
```

Windows 下也可以双击或执行：

```bat
start.bat
```

首次启动会自动创建数据库表。如果 `app_documents` 为空，会用 `src/main/resources/data/store.json` 初始化演示数据。

## 前端对接

前端默认通过 Vite 代理访问 `http://localhost:3001/api`，所以 Spring Boot 后端启动在 3001 端口后，前端无需修改即可访问。

核心接口保持兼容：

- `POST /api/auth/login`
- `GET /api/dashboard`
- `GET/POST/PUT/DELETE /api/resources/{resource}`
- `POST /api/resources/{resource}/batch`
- `POST /api/resources/{resource}/batch-delete`
- `POST /api/reimbursements/pre-settle`
- `POST /api/reimbursements/settle`
- `POST /api/reimbursements/{id}/cancel`
- `GET /api/queries/person-expenses/{personId}`
