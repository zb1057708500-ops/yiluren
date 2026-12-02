# 引路人 · 校园失物招领智能匹配平台（Spring Boot + Vue 版）

> 生活服务类 · 失物招领系统
> 后端 Spring Boot 3.2 + MyBatis-Plus + MySQL 8，前端 Vue 3 + Element Plus，布局参考若依（RuoYi）

---

## 一、已经跑起来了

本项目**已在本机编译并验证通过**：

- 后端 27 条接口自测全部通过
- 前端页面已用无头浏览器截图验证（登录页、数据看板）

数据库 `yiluren` 已创建，含 3 个账号、12 条演示信息。

---

## 二、环境要求

| 组件 | 版本 | 说明 |
|---|---|---|
| JDK | 17 | 已验证 |
| Maven | 3.6+ | 已验证 |
| MySQL | 8.0 | 本项目用 `root / 830683`，端口 3306 |
| 浏览器 | Chrome / Edge | 前端无需 Node 构建 |

> 前端库（Vue、Element Plus）已下载到 `src/main/resources/static/lib/`，**离线可用**，不需要 npm install。

---

## 三、运行方式

### 方式 A：直接用 IDEA（推荐，方便演示和改代码）

1. 打开 IDEA → `File → Open` → 选择 `yiluren-java` 文件夹（有 `pom.xml` 的那层）
2. 等待 Maven 自动导入依赖（首次约 1-3 分钟）
3. 确认 `src/main/resources/application.yml` 里的数据库密码是 `830683`
4. 运行 `YilurenApplication` 的 `main` 方法
5. 浏览器打开 <http://127.0.0.1:8080>

### 方式 B：命令行打包运行

```bash
cd yiluren-java
mvn clean package -DskipTests
java -jar target/yiluren.jar
```

浏览器打开 <http://127.0.0.1:8080>

### 方式 C：双击脚本

双击 `start.bat`（会自动打包并启动）。

---

## 四、数据库

如果数据库被删了或换电脑，执行一次即可：

```bash
mysql -uroot -p830683 < sql/schema.sql
```

脚本会重建 `yiluren` 库、建 5 张表、写入 3 个账号和 12 条演示数据。

> 隐藏特征的答案已经在脚本里预置：水杯 `ZBY`、雨伞 `3`、校园卡 `小猫`、耳机 `2`、教材 `张明`。

### 表结构

| 表 | 说明 |
|---|---|
| `sys_user` | 用户（账号、昵称、SHA-256 加盐密码、角色） |
| `biz_post` | 失物 / 招领信息（类型、分类、颜色、标签、隐藏特征） |
| `biz_match` | 匹配结果（三维分数、综合分、理由） |
| `biz_claim` | 认领记录（答题次数、状态） |
| `sys_notice` | 消息通知 |

---

## 五、演示账号

| 角色 | 账号 | 密码 | 能做什么 |
|---|---|---|---|
| 管理员 | `admin` | `123456` | 看板、用户管理、下架信息 |
| 失主 | `demo_loser` | `123456` | 发布失物、看匹配、被认领 |
| 拾获者 | `demo_finder` | `123456` | 发布招领、申请认领 |

---

## 六、项目结构

```
yiluren-java/
├─ pom.xml
├─ sql/schema.sql                建库脚本（含演示数据）
├─ src/main/java/com/yiluren/
│  ├─ YilurenApplication.java    启动类
│  ├─ config/                    WebConfig（拦截器 + CORS）、InitRunner（启动补偿匹配）
│  ├─ common/                    Result、BizException、AuthInterceptor、全局异常处理
│  ├─ controller/                Auth / Post / Claim / System 四个控制器
│  ├─ service/                   PostService（业务）、MatchService（匹配算法）
│  ├─ entity/                    SysUser、BizPost、BizMatch、BizClaim、SysNotice
│  ├─ mapper/                    MyBatis-Plus Mapper
│  └─ util/SecurityUtils.java    JWT 签发校验 + 密码加盐哈希
└─ src/main/resources/
   ├─ application.yml
   └─ static/                    前端（Vue3 + Element Plus）
      ├─ index.html
      ├─ app.js
      ├─ app.css
      └─ lib/                    Vue、Element Plus、图标（本地化，离线可用）
```

---

## 七、核心算法：三段式匹配

代码在 `service/MatchService.java` + `PostService.runMatch()`。

```
① 粗筛（规则，0 成本）
   类型互补 + 分类相同 + 时间窗 ±30 天 + 排除自己
   → 候选从全部压到个位数

② 召回（加权打分，可解释）
   文本相似度 0.45   UTF-8 按字切分的 bigram 余弦
   标签相似度 0.35   物品族 0.45 + 关键词 Jaccard 0.25 + 颜色 0.30
   时空接近度 0.20   地点 Jaccard 0.6 + 时间衰减 0.4
   → Top-20

③ 重排过滤
   低于 0.32 丢弃，生成中文理由
   → Top-5 展示给用户
```

实测：发布「深蓝色不锈钢保温杯，杯身有白色贴纸，图书馆四楼」，
命中「捡到一个深色水杯」，相似度 74%，理由：
*同为保温杯、贴纸，颜色接近（蓝/深蓝），地点相同：图书馆四楼，时间相差 1 小时*。

---

## 八、接口一览

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/auth/login` | 登录，返回 JWT |
| GET | `/api/auth/me` | 当前用户 |
| GET | `/api/posts?type=&category=&keyword=` | 列表 + 搜索 |
| GET | `/api/posts/{id}` | 详情（含匹配列表） |
| POST | `/api/posts` | 发布（自动匹配） |
| PUT | `/api/posts/{id}` | 编辑 |
| DELETE | `/api/posts/{id}` | 删除 |
| POST | `/api/posts/{id}/claim` | 认领（回答隐藏特征） |
| GET | `/api/my/claims` | 我的认领 |
| POST | `/api/claims/{id}/return` | 确认归还 |
| GET | `/api/my/posts` | 我的发布 |
| GET | `/api/notices` | 通知 |
| GET | `/api/dashboard` | 看板统计 |
| GET | `/api/admin/users` | 用户列表（管理员） |
| POST | `/api/admin/users/{id}/status` | 停用/启用 |
| POST | `/api/admin/posts/{id}/takedown` | 下架 |

鉴权：请求头 `Authorization: Bearer <token>`，由 `AuthInterceptor` 统一校验，`/api/admin/**` 额外要求 admin 角色。

---

## 九、自测

```bash
node test_api.js
```

27 条用例：登录鉴权、列表搜索、发布匹配、详情、认领答错/答对、通知、看板、归还闭环、管理端权限。

---

## 十、与 C++ 版的关系

工作区里另有两套实现，可按答辩需要选用：

| 版本 | 技术 | 定位 |
|---|---|---|
| `yiluren-cpp/` | C++17 + Winsock2 + 线程池 | 操作系统实训，体现并发与套接字 |
| `yiluren-java/` | Spring Boot + Vue + MySQL | 软件工程实训，体现分层架构与工程规范 |
| `yiluren/` | Node.js 原型 | 最早的原型，可忽略 |

---

## 十一、已知边界

- 图片上传未接入（前端无上传控件），生产可接 MinIO/OSS。
- 未接真实大模型，标签抽取用规则实现；接模型只需替换 `MatchService.extractTags / guessCategory`。
- 未使用 Redis（JWT 无状态，不需要会话存储）；如需缓存匹配结果可在 `PostService` 加 `@Cacheable`。
- 未做单元测试，只有接口级自测脚本。

---

## 十二、账号与资料（v2 新增）

### 注册
登录页右上角有「登录 / 注册」切换。注册时需选择身份（**失主**或**拾获者**），
系统会校验：

| 校验项 | 规则 |
|---|---|
| 账号 | 3–20 位字母、数字或下划线，不能重复 |
| 昵称 | 2–12 位汉字、字母或数字 |
| 密码 | 至少 6 位，两次输入必须一致 |
| 身份 | 只能注册为失主或拾获者，**不能注册成管理员** |

注册成功后自动登录，直接进入用户端。

### 修改自己的资料
登录后点右上角头像 → **修改资料**，可以改：

- 登录账号（改完需用新账号登录，旧账号立即失效）
- 昵称、学号
- 密码（需先输入原密码）

后端 `PUT /api/auth/profile` 与 `PUT /api/auth/password` 只作用于当前登录用户，
不能修改他人资料。

---

## 十三、换一台电脑也能直接用（重点）

程序**会自动建库建表**，对方只需要装好 JDK 17 和 MySQL 8，其余全自动：

1. 启动 MySQL（root 密码记下来）
2. 双击 `start.bat`，或在命令行执行：
   ```bash
   java -jar yiluren.jar --spring.datasource.password=对方机器的MySQL密码
   ```
3. 首次启动会自动完成：
   - 创建数据库 `yiluren`（`createDatabaseIfNotExist=true`）
   - 建 5 张表（`schema.sql`，幂等，重复启动不会重复建）
   - 写入 3 个演示账号 + 12 条演示数据（`INSERT IGNORE`，不会覆盖已有数据）
4. 浏览器打开 `http://127.0.0.1:8080` 即可使用全部功能

### 数据库密码怎么改

三种方式，任选其一：

| 方式 | 做法 |
|---|---|
| 命令行参数 | `java -jar yiluren.jar --spring.datasource.password=新密码` |
| 环境变量 | 设置 `DB_PASSWORD=新密码` 后启动 |
| 改配置文件 | 解压 jar 中的 `application.yml` 修改后重新打包 |

配置项支持环境变量覆盖：`DB_HOST` / `DB_PORT` / `DB_NAME` / `DB_USER` / `DB_PASSWORD`。

### 已验证
把数据库整个 `DROP DATABASE yiluren` 后重启程序，系统自动重建了全部表结构与演示数据，
登录、发布、匹配、认领功能全部正常——说明打包给别人用没有问题。

---

## 十四、v2 变更清单

| 变更 | 说明 |
|---|---|
| 新增注册 | 登录页支持注册，可选失主 / 拾获者身份 |
| 新增修改资料 | 可改账号、昵称、学号、密码 |
| 登录框去提示 | 输入框不再有占位文字 |
| 权限加固 | 注册接口加入白名单；资料接口只允许操作自己 |
| 数据库自初始化 | 换机器免手工建库，启动即用 |
| 启动脚本增强 | 端口占用自动打开浏览器，新增 stop.bat |
