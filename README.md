# Bao RagFlow

一个基于 RAG (Retrieval-Augmented Generation) 的智能问答系统，支持文件上传、文档解析、向量化和实时对话。

## 功能特性

- 🔐 JWT 认证登录/注册
- 📁 文件上传管理（支持 PDF、Word、PPT、TXT 等）
- 📄 文档解析与文本分块
- 🔍 向量化存储与混合搜索
- 💬 实时 RAG 对话（WebSocket 流式响应）
- 📚 对话历史管理

## 技术栈

### 后端
- Spring Boot 3.4.2
- Spring Security + JWT
- Spring WebSocket
- JPA/Hibernate
- Elasticsearch
- MinIO
- Kafka
- Redis
- MySQL

### 前端
- React 19
- TypeScript
- Ant Design 5
- Vite
- Zustand
- Axios

## 快速开始

### 环境要求

- JDK 17+
- Node.js 18+
- MySQL 8.0+
- Redis 6.0+
- Elasticsearch 7.0+
- MinIO
- Kafka 2.8+

### 配置说明

1. **复制配置文件模板**

```bash
cp src/main/resources/application.yml.example src/main/resources/application.yml
```

2. **配置环境变量或直接编辑 `application.yml`**

主要需要配置的敏感信息：

- **数据库配置**
  - `DB_HOST`: MySQL 主机地址
  - `DB_PORT`: MySQL 端口（默认 3306）
  - `DB_NAME`: 数据库名称
  - `DB_USERNAME`: 数据库用户名
  - `DB_PASSWORD`: 数据库密码

- **Redis 配置**
  - `REDIS_HOST`: Redis 主机地址
  - `REDIS_PORT`: Redis 端口（默认 6379）
  - `REDIS_PASSWORD`: Redis 密码

- **Elasticsearch 配置**
  - `ES_HOST`: Elasticsearch 主机地址
  - `ES_PORT`: Elasticsearch 端口（默认 9200）
  - `ES_USERNAME`: Elasticsearch 用户名
  - `ES_PASSWORD`: Elasticsearch 密码

- **MinIO 配置**
  - `MINIO_ENDPOINT`: MinIO 服务地址
  - `MINIO_ACCESS_KEY`: MinIO 访问密钥
  - `MINIO_SECRET_KEY`: MinIO 密钥
  - `MINIO_BUCKET`: 存储桶名称

- **Kafka 配置**
  - `KAFKA_BOOTSTRAP_SERVERS`: Kafka 服务器地址

- **API Keys**
  - `QWEN_API_KEY`: 通义千问 API Key
  - `EMBEDDING_API_KEY`: 向量化 API Key

- **JWT 配置**
  - `JWT_SECRET_KEY`: JWT 签名密钥（建议使用强随机字符串）

- **管理员配置**
  - `ADMIN_USERNAME`: 管理员用户名
  - `ADMIN_PASSWORD`: 管理员密码

### 启动后端

```bash
mvn spring-boot:run
```

后端服务默认运行在 `http://localhost:8081`

### 启动前端

```bash
cd frontend
npm install
npm run dev
```

前端服务默认运行在 `http://localhost:5173`

## 项目结构

```
bao-ragflow/
├── src/main/java/com/alibaba/
│   ├── client/          # 外部 API 客户端（Qwen、Embedding）
│   ├── config/          # 配置类（Security、WebSocket、Kafka 等）
│   ├── controller/      # REST API 控制器
│   ├── handler/         # WebSocket 处理器
│   ├── service/         # 业务逻辑服务
│   ├── repository/      # 数据访问层
│   ├── model/           # 数据模型
│   └── utils/           # 工具类
├── src/main/resources/
│   ├── application.yml.example  # 配置文件模板
│   └── es-mappings/     # Elasticsearch 映射配置
└── frontend/            # React 前端应用
```

## API 文档

### 认证接口

- `POST /api/v1/users/register` - 用户注册
- `POST /api/v1/users/login` - 用户登录

### 文件管理接口

- `POST /api/v1/upload` - 上传文件
- `GET /api/v1/upload/info/{fileMd5}` - 获取文件信息
- `DELETE /api/v1/upload/{fileMd5}` - 删除文件

### 文档处理接口

- `POST /api/v1/parse/{fileMd5}` - 解析文档
- `GET /api/v1/parse/{fileMd5}/chunks` - 获取文本块列表
- `POST /api/v1/vectorize/{fileMd5}` - 向量化文档

### 对话接口

- `POST /api/v1/chat/message` - 发送消息（HTTP）
- `WS /ws/chat` - WebSocket 实时对话

## 安全说明

⚠️ **重要**: 请勿将包含真实 API Key 和密码的 `application.yml` 文件提交到版本控制系统。

- `application.yml` 已在 `.gitignore` 中排除
- 使用 `application.yml.example` 作为配置模板
- 生产环境建议使用环境变量或配置中心管理敏感信息

## 许可证

MIT License

