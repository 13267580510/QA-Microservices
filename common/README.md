# Common Service - 共享服务模块

## 模块介绍

`common-service` 是一个共享类库模块，用于存放整个微服务架构中的公共类、工具类、枚举、DTO、异常等。

## 模块结构

```
common-service/
├── src/
│   └── main/
│       └── java/
│           └── org/
│               └── example/
│                   └── common/
│                       ├── Api.java                          # 统一API响应封装
│                       ├── dto/                              # 数据传输对象
│                       │   ├── PageRequest.java             # 分页请求参数
│                       │   └── PageResult.java              # 分页响应结果
│                       ├── enums/                            # 枚举类
│                       │   └── ResultCode.java              # 响应状态码枚举
│                       ├── exception/                        # 异常类
│                       │   └── BusinessException.java       # 业务异常
│                       └── util/                             # 工具类
│                           ├── JwtUtil.java                 # JWT工具
│                           ├── Md5Util.java                 # MD5工具
│                           └── DateUtil.java                # 日期时间工具
└── pom.xml
```

## 功能说明

### 1. 统一响应封装 (Api)

所有接口统一返回格式：

```java
{
    "code": 200,
    "success": true,
    "message": "操作成功",
    "data": { ... }
}
```

使用示例：
```java
// 成功响应（带数据）
return Api.success(data);

// 成功响应（带消息和数据）
return Api.success("操作成功", data);

// 失败响应
return Api.error("操作失败");

// 失败响应（带状态码）
return Api.error(404, "资源不存在");
```

### 2. 响应状态码枚举 (ResultCode)

预定义常用状态码：
- `SUCCESS(200)` - 操作成功
- `ERROR(500)` - 操作失败
- `BAD_REQUEST(400)` - 请求参数错误
- `UNAUTHORIZED(401)` - 未授权
- `FORBIDDEN(403)` - 拒绝访问
- `NOT_FOUND(404)` - 资源不存在
- 以及更多业务相关状态码...

### 3. 业务异常 (BusinessException)

统一的业务异常处理：

```java
// 抛出异常
throw new BusinessException(ResultCode.DATA_NOT_FOUND);

// 自定义消息
throw new BusinessException(ResultCode.OPERATION_FAILED, "具体错误原因");
```

### 4. 工具类

#### JwtUtil - JWT 工具
- 生成 Token
- 解析 Token
- 验证 Token
- 获取 Claims

#### Md5Util - MD5 工具
- 字符串 MD5
- 字节数组 MD5
- MD5 验证

#### DateUtil - 日期时间工具
- 日期格式化
- 日期解析
- 日期转换

### 5. 分页相关

#### PageRequest - 分页请求
```java
PageRequest pageRequest = PageRequest.of(1, 10, "createTime", "desc");
```

#### PageResult - 分页结果
```java
PageResult<User> result = PageResult.of(list, total, pageNum, pageSize);
```

## 使用方式

### 1. 在 pom.xml 中添加依赖

```xml
<dependency>
    <groupId>org.example</groupId>
    <artifactId>common-service</artifactId>
    <version>0.0.1-SNAPSHOT</version>
</dependency>
```

### 2. 在各微服务中使用

```java
// 使用统一响应
import org.example.common.Api;

// 使用工具类
import org.example.common.util.JwtUtil;
import org.example.common.util.Md5Util;

// 使用异常
import org.example.common.exception.BusinessException;

// 使用枚举
import org.example.common.enums.ResultCode;

// 使用分页
import org.example.common.dto.PageRequest;
import org.example.common.dto.PageResult;
```

## 配置说明

### JWT 配置（在application.yml 中）

```yaml
jwt:
  secret: your-secret-key-here
  expiration: 86400000  # 24小时（毫秒）
```

## 扩展指南

### 添加新的工具类

在 `util` 包下创建新的工具类：

```java
package org.example.common.util;

public class YourUtil {
    // 工具方法
}
```

### 添加新的枚举

在 `enums` 包下创建新的枚举类：

```java
package org.example.common.enums;

public enum YourEnum {
    // 枚举值
}
```

### 添加新的 DTO

在 `dto` 包下创建新的数据传输对象：

```java
package org.example.common.dto;

@Data
public class YourDTO {
    // 字段
}
```

## 注意事项

1. **避免循环依赖**：common-service 不应该依赖其他业务模块
2. **保持轻量级**：只包含真正通用的类和工具
3. **向后兼容**：修改公共类时要注意兼容性
4. **充分测试**：公共类的改动会影响所有模块，需要充分测试

## 版本历史

- v0.0.1-SNAPSHOT - 初始版本
  - 统一响应封装
  - 基础工具类
  - 分页支持
  - 异常处理
