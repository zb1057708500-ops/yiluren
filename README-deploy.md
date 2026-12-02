# 把「引路人」发布成公网可访问的网址

> 目标：老师/同学点开一个链接就能用，不用装任何东西。

---

## 先搞清楚：GitHub 不能直接跑这个网站

| 平台 | 能做什么 | 不能做什么 |
|---|---|---|
| **GitHub 仓库** | 存放源码，展示给人看 | 不能运行 Java 程序 |
| **GitHub Pages** | 只能放静态网页（HTML/CSS/JS） | 没有后端，页面打开是空的 |
| **Render / Railway** | 能跑 Spring Boot，给公网域名 | 需要注册账号 |
| **自己的电脑 + 内网穿透** | 立刻能用，但电脑必须开着 | 关机就失效 |

所以正确做法是：**GitHub 放代码 + Render 跑程序**。

---

## 方案 A：Render 部署（推荐，免费，网址长期有效）

### 第一步：把代码推到 GitHub

1. 打开 <https://github.com/new>，新建仓库 `yiluren`（不要勾选 README）
2. 在 `E:\yiluren-java` 目录打开命令行，执行：

```bash
git init
git add .
git commit -m "引路人 · 校园失物招领智能匹配平台"
git branch -M main
git remote add origin https://github.com/你的用户名/yiluren.git
git push -u origin main
```

> `.gitignore` 已经写好，不会把 jar、target、日志传上去。

### 第二步：准备一个云数据库（Render 不提供免费 MySQL）

免费可选：**TiDB Cloud**（MySQL 兼容，免费 5GB）或 **Aiven**。

以 TiDB Cloud 为例：
1. 注册 <https://tidbcloud.com>，创建 Serverless 集群
2. 点 Connect，拿到 `Host` / `Port` / `User` / `Password`
3. 用任意客户端连上去，把 `sql/schema.sql` 执行一遍

### 第三步：在 Render 部署

1. 注册 <https://render.com>，选 **New → Web Service**
2. 连接你的 GitHub 仓库
3. 关键设置：
   - Runtime：**Docker**（仓库里已有 Dockerfile）
   - Instance Type：Free
4. 添加环境变量（Environment）：

| 变量名 | 值 |
|---|---|
| `DB_HOST` | TiDB 给你的 Host |
| `DB_PORT` | 4000（TiDB 默认） |
| `DB_NAME` | yiluren |
| `DB_USER` | TiDB 用户名 |
| `DB_PASSWORD` | TiDB 密码 |

5. 点 Create，等 3–5 分钟构建完成
6. 拿到网址，形如 `https://yiluren-xxxx.onrender.com`

### 第四步：提交到作业里

```
可运行作品：Web 链接 https://yiluren-xxxx.onrender.com
测试账号：admin / demo_loser / demo_finder，密码均为 123456
访问说明：打开链接即可，无需安装
```

> 免费版 15 分钟无人访问会休眠，再次打开需要等 30 秒左右唤醒，属正常现象。

---

## 方案 B：内网穿透（今天就能用，不用注册云平台）

适合：先给老师看一眼，或者答辩当场演示。

1. 下载 cloudflared（如果自动下载失败，用浏览器打开下面的地址手动下载）：
   <https://github.com/cloudflare/cloudflared/releases/latest/download/cloudflared-windows-amd64.exe>
2. 把下载的文件放到 `E:\yiluren-java\`，重命名为 `cloudflared.exe`
3. 双击 `start.bat` 启动网站（保持窗口开着）
4. 再开一个命令行，进入 `E:\yiluren-java`，执行：

```bat
cloudflared.exe tunnel --url http://127.0.0.1:8080
```

5. 窗口里会出现一行，形如：

```
https://random-words-here.trycloudflare.com
```

这个地址**任何人**都能打开，指向你电脑上的网站。

⚠️ 限制：
- 你的电脑必须开着，窗口不能关
- 每次重启地址会变
- 适合演示，不适合长期提交

---

## 方案 C：学生云服务器（最稳，约 10 元/月）

适合要长期挂着、答辩时不能掉链子的情况。

1. 买一台阿里云/腾讯云学生机（2核2G，装 Ubuntu 22.04）
2. 在服务器上装 JDK 17 + MySQL 8：

```bash
sudo apt update && sudo apt install -y openjdk-17-jre mysql-server
sudo mysql -e "CREATE DATABASE yiluren DEFAULT CHARACTER SET utf8mb4;"
sudo mysql -e "CREATE USER 'yl'@'%' IDENTIFIED BY '你的密码';"
sudo mysql -e "GRANT ALL ON yiluren.* TO 'yl'@'%'; FLUSH PRIVILEGES;"
```

3. 把 `yiluren.jar` 和 `data.sql` 传上去（WinSCP 或 `scp`）

```bash
mysql -uroot yiluren < data.sql
nohup java -jar yiluren.jar \
  --spring.datasource.url="jdbc:mysql://127.0.0.1:3306/yiluren?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true" \
  --spring.datasource.password=你的密码 > app.log 2>&1 &
```

4. 安全组放行 8080，访问 `http://服务器公网IP:8080`

---

## 三种方案对比

| | 免费 | 网址稳定 | 电脑要开着 | 上手难度 |
|---|---|---|---|---|
| A. Render | ✅ | ✅ | ❌ | 中 |
| B. 内网穿透 | ✅ | ❌ 每次变 | ✅ 必须 | 低 |
| C. 云服务器 | ❌ 约10元/月 | ✅ | ❌ | 中高 |

**建议**：现在用 B 给老师看效果，提交前花 30 分钟做 A。
