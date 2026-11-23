# 项目协作约定

每次接手先读同目录的《项目进度.md》。V1.0 需求以项目上一级目录的《V1.0业务接口.docx》和《V1.0总览.docx》为准。

## 工作方式
- 后端优先，前端暂缓。用户问思路、可行性时先讨论；明确要求动手后再修改。实现接口后给出可在 Apifox 复现的测试步骤。
- 每次改变接口、数据库、配置、开发计划，或得到新的测试或验收结果，都在同一次工作结束前更新《项目进度.md》：记日期、接口编号、实际变化、验证结果和下一步。新增或改变长期约定时同步更新本文件。
- 区分已实现、自动化测试通过、用户手动验收通过；没测的不要写成通过。两份文档都不要记录密码、JWT 密钥或实际 Token。

## 后端约定
- Java 21、Spring Boot、MyBatis-Plus、MySQL；用本机 Maven。
- Controller 按 admin、user、auth 分包，用 `@folder` 指定 Apifox 目录。Service 分接口和 impl 实现类。Controller、Service、实现类和 Mapper 的业务方法前写简短多行注释。
- `pojo.dto` 和 `pojo.vo` 类名分别以 DTO、VO 结尾；`pojo.entity` 类名不加后缀。使用普通字段类和 Lombok `@Data`，不用 record。使用明确类型，不用 var；构造器依赖注入用 `@RequiredArgsConstructor`。
- 枚举放在 enumeration 包。复杂联查和动态 SQL 放在 Mapper XML，简单操作优先使用 MyBatis-Plus 或简短注解。
- 统一返回 `Result<T>`；成功时 code 为 1，msg 可以为 null。
- Controller 不保留局部异常处理方法；业务异常和 MVC 参数异常统一由 `exception.GlobalExceptionHandler` 转换为 `Result<T>` 与 HTTP 状态码。Spring Security 过滤器链和应用启动配置异常仍由各自机制处理。