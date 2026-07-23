# 医保中心报销系统

基于需求规约、功能结构、数据库一览表、参数表和数据表生成的本地前后端演示系统。

## 技术栈

- 前端：Vue 3、Vite、Element Plus、Pinia、Vue Router、Axios、xlsx
- 后端：Java 17、Spring Boot 3、Spring Web、Spring JDBC、JWT、MySQL 8
- 数据：运行期存储在 MySQL，`springboot-backend/src/main/resources/data/store.json` 作为首次初始化种子数据

## 本地地址

```text
前端：http://localhost:5173
后端：http://localhost:3001
```

## 登录账号

```text
账号：admin
密码：admin123
```

## 常用命令

```bash
npm install
npm run build:api
npm run dev
npm run build
```

后端默认连接：

```text
MYSQL_HOST=127.0.0.1
MYSQL_PORT=3306
MYSQL_DATABASE=medical_insurance_center
MYSQL_USER=root
MYSQL_PASSWORD=123456
```

也可以进入 `springboot-backend` 单独启动后端：

```bash
mvn clean package -DskipTests
java -jar target/medical-insurance-springboot-1.0.0.jar
```

## 已实现范围

- token 存取与路由守卫
- Axios 全局请求 token 注入、响应解包和 401 控制
- 顶部搜索、科室筛选、时间筛选、主题色切换等交互
- 医疗基础信息维护：药品、诊疗项目、服务设施、病种、定点医疗机构、待遇参数
- 资源数据新增、编辑、删除、批量新增
- Excel 导入转新增数据、Excel 批量新增、按当前筛选导出 Excel
- 医疗待遇审批：人员就诊机构审批、特检特治审批
- 医保中心报销：人员查询、目录检索、处方明细、预结算、结算
- 取消报销：生成负记录并回滚年度累计
- 综合查询：人员年度费用累计和报销明细查询
