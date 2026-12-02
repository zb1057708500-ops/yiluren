========================================
 引路人 · 迁移到另一台电脑（含数据）
========================================

一、对方电脑需要
   1. JDK 17
   2. MySQL 8（记住 root 密码）
   3. 本压缩包内的全部文件

二、先导入数据（关键，别跳过）
   把 data.sql 放在当前目录，打开命令行执行：

     mysql -uroot -p你的密码 -e "CREATE DATABASE IF NOT EXISTS yiluren DEFAULT CHARACTER SET utf8mb4;"
     mysql -uroot -p你的密码 --default-character-set=utf8mb4 yiluren < data.sql

   导入完成后：你发布过的所有信息、注册的账号、认领与核销记录都会回来。

三、启动
   java -jar yiluren.jar --spring.datasource.password=你的密码
   或者双击 start.bat（默认密码 830683，不一致时它会启动失败，请用上面的命令）

四、打开浏览器
   http://127.0.0.1:8080

五、账号
   admin / demo_loser / demo_finder，密码均 123456
   你在原电脑注册的账号，导入数据后同样可以用原账号密码登录

六、以后怎么备份
   双击 backup.bat，会在 backups 目录生成 带时间戳.sql
   换电脑前先备份一次，把最新的 sql 拷走即可