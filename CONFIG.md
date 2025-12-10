# 配置指南

本文档说明如何配置 Bao RagFlow 项目的敏感信息。

## 配置文件设置

### 1. 创建本地配置文件

```bash
# 复制配置模板
cp src/main/resources/application.yml.example src/main/resources/application.yml

# 编辑配置文件，填入你的实际配置
vim src/main/resources/application.yml
```

### 2. 使用环境变量（推荐）

Spring Boot 支持使用环境变量覆盖配置。你可以：

**方式一：在系统环境变量中设置**

```bash
export DB_PASSWORD=your_password
export QWEN_API_KEY=sk-your-key
# ... 其他环境变量
```

**方式二：使用 `.env` 文件（需要额外插件）**

创建 `.env` 文件（已在 `.gitignore` 中排除）：

```env
DB_PASSWORD=your_password
QWEN_API_KEY=sk-your-key
EMBEDDING_API_KEY=sk-your-key
JWT_SECRET_KEY=your-jwt-secret
REDIS_PASSWORD=your_redis_password
ES_PASSWORD=your_es_password
MINIO_SECRET_KEY=your_minio_secret
ADMIN_PASSWORD=your_admin_password
```

## 必需配置项

### 数据库配置

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/baoragflow?useSSL=false&serverTimezone=UTC
    username: root
    password: ${DB_PASSWORD:your_password}  # 使用环境变量或直接填写
```

### Redis 配置

```yaml
spring:
  data:
    redis:
      host: localhost
      port: 6379
      password: ${REDIS_PASSWORD:your_redis_password}
```

### Elasticsearch 配置

```yaml
elasticsearch:
  host: localhost
  port: 9200
  username: elastic
  password: ${ES_PASSWORD:your_es_password}
```

### MinIO 配置

```yaml
minio:
  endpoint: http://localhost:9000
  accessKey: minioadmin
  secretKey: ${MINIO_SECRET_KEY:minioadmin}
  bucketName: uploads
```

### Kafka 配置

```yaml
spring:
  kafka:
    bootstrap-servers: localhost:9092
```

### API Keys

#### 通义千问 API Key

1. 访问 [阿里云 DashScope](https://dashscope.console.aliyun.com/)
2. 创建 API Key
3. 配置到 `application.yml`:

```yaml
qwen:
  api:
    url: https://dashscope.aliyuncs.com/compatible-mode/v1
    model: qwen-plus
    key: ${QWEN_API_KEY:sk-your-key-here}
```

#### 向量化 API Key

```yaml
embedding:
  api:
    url: https://dashscope.aliyuncs.com/compatible-mode/v1
    key: ${EMBEDDING_API_KEY:sk-your-key-here}
    model: text-embedding-v4
```

### JWT 密钥

生成一个安全的 JWT 密钥：

```bash
# 使用 OpenSSL 生成随机密钥
openssl rand -base64 32
```

配置到 `application.yml`:

```yaml
jwt:
  secret-key: ${JWT_SECRET_KEY:your-generated-secret-key}
  expiration: 86400000  # 24小时
```

## 生产环境建议

1. **使用配置中心**: 如 Spring Cloud Config、Nacos、Apollo 等
2. **使用密钥管理服务**: 如 AWS Secrets Manager、Azure Key Vault
3. **环境变量**: 在容器或服务器环境中设置环境变量
4. **加密存储**: 对敏感配置进行加密存储

## 验证配置

启动应用后，检查日志确认：

- ✅ 数据库连接成功
- ✅ Redis 连接成功
- ✅ Elasticsearch 连接成功
- ✅ MinIO 连接成功
- ✅ Kafka 连接成功
- ✅ API Key 验证通过

如果出现连接错误，请检查对应的配置项。

