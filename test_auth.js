'use strict';
/** 注册 / 改资料 / 改密码 自测 */
const BASE = 'http://127.0.0.1:8080/api';
let pass = 0, fail = 0;
const ok = (c, m) => { if (c) { pass++; console.log('  ✓ ' + m); } else { fail++; console.log('  ✗ ' + m); } };
async function call(m, p, b, t) {
  const r = await fetch(BASE + p, {
    method: m,
    headers: { 'Content-Type': 'application/json', ...(t ? { Authorization: 'Bearer ' + t } : {}) },
    body: b ? JSON.stringify(b) : undefined,
  });
  return r.json();
}

(async () => {
  const uname = 'stu' + Date.now().toString().slice(-6);

  console.log('\n[1] 注册');
  const r1 = await call('POST', '/auth/register', {
    username: uname, nickname: '王小明', password: 'abc123', password2: 'abc123', userType: 1, studentNo: '202511169999',
  });
  ok(r1.code === 200 && r1.data.token, '注册成功并返回 token');
  ok(r1.data.user.userType === 1 && r1.data.user.role === 'user', '身份为失主，角色为普通用户');
  const token = r1.data.token;

  console.log('\n[2] 注册校验');
  const dup = await call('POST', '/auth/register', { username: uname, nickname: '重复', password: 'abc123', password2: 'abc123', userType: 1 });
  ok(dup.code !== 200 && dup.msg.includes('已被注册'), '重复账号被拒：' + dup.msg);
  const bad = await call('POST', '/auth/register', { username: 'ab', nickname: '短', password: '1', password2: '1', userType: 1 });
  ok(bad.code !== 200, '账号过短被拒：' + bad.msg);
  const mismatch = await call('POST', '/auth/register', { username: uname + 'x', nickname: '测试', password: 'abc123', password2: 'abc124', userType: 1 });
  ok(mismatch.code !== 200, '两次密码不一致被拒：' + mismatch.msg);
  const adminTry = await call('POST', '/auth/register', { username: uname + 'y', nickname: '测试', password: 'abc123', password2: 'abc123', userType: 0 });
  ok(adminTry.code !== 200, '不能注册成管理员：' + adminTry.msg);

  console.log('\n[3] 新账号登录');
  const l1 = await call('POST', '/auth/login', { username: uname, password: 'abc123' });
  ok(l1.code === 200 && l1.data.user.nickname === '王小明', '新账号可登录');

  console.log('\n[4] 修改自己的资料');
  const newName = uname + '_v2';
  const p1 = await call('PUT', '/auth/profile', { username: newName, nickname: '王小明改名', studentNo: '202511168888' }, token);
  ok(p1.code === 200 && p1.data.username === newName, '账号改名为 ' + newName);
  ok(p1.data.nickname === '王小明改名', '昵称已更新');
  const l2 = await call('POST', '/auth/login', { username: newName, password: 'abc123' });
  ok(l2.code === 200, '可用新账号登录');
  const l3 = await call('POST', '/auth/login', { username: uname, password: 'abc123' });
  ok(l3.code !== 200, '旧账号已失效');

  console.log('\n[5] 账号冲突校验');
  const conflict = await call('PUT', '/auth/profile', { username: 'admin' }, token);
  ok(conflict.code !== 200 && conflict.msg.includes('占用'), '改成已存在账号被拒：' + conflict.msg);

  console.log('\n[6] 修改密码');
  const badPwd = await call('PUT', '/auth/password', { oldPassword: 'wrong', newPassword: 'new123' }, token);
  ok(badPwd.code !== 200, '原密码错误被拒：' + badPwd.msg);
  const chg = await call('PUT', '/auth/password', { oldPassword: 'abc123', newPassword: 'new123' }, token);
  ok(chg.code === 200, '密码修改成功');
  const l4 = await call('POST', '/auth/login', { username: newName, password: 'new123' });
  ok(l4.code === 200, '新密码可登录');

  console.log('\n[7] 权限：新用户只能看到自己的信息');
  const mine = await call('GET', '/my/posts', null, token);
  ok(mine.code === 200 && mine.data.length === 0, '新账号暂无发布，数据隔离正确');
  const steal = await call('PUT', '/posts/1', { title: '篡改' }, token);
  ok(steal.code === 403, '改他人信息被拒：' + steal.msg);

  console.log(`\n结果：${pass} 通过，${fail} 失败\n`);
  process.exit(fail ? 1 : 0);
})();
