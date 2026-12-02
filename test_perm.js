'use strict';
/** 权限校验：用户不能改别人的信息，管理员可以 */
const BASE = 'http://127.0.0.1:8080/api';
async function call(m, p, b, t) {
  const r = await fetch(BASE + p, {
    method: m,
    headers: { 'Content-Type': 'application/json', ...(t ? { Authorization: 'Bearer ' + t } : {}) },
    body: b ? JSON.stringify(b) : undefined,
  });
  return r.json();
}
(async () => {
  const u = (await call('POST', '/auth/login', { username: 'demo_loser', password: '123456' })).data.token;
  const a = (await call('POST', '/auth/login', { username: 'admin', password: '123456' })).data.token;

  // id=2 是 demo_finder 的招领
  const r1 = await call('PUT', '/posts/2', { title: '被篡改' }, u);
  console.log((r1.code === 403 ? '✓' : '✗') + ' 普通用户改他人信息被拒: ' + r1.msg);

  const r2 = await call('DELETE', '/posts/2', null, u);
  console.log((r2.code === 403 ? '✓' : '✗') + ' 普通用户删他人信息被拒: ' + r2.msg);

  // id=1 是自己的
  const r3 = await call('PUT', '/posts/1', { title: '蓝色保温杯丢了' }, u);
  console.log((r3.code === 200 ? '✓' : '✗') + ' 普通用户改自己的信息允许: ' + r3.msg);

  // 管理员改任意
  const r4 = await call('PUT', '/posts/2', { title: '捡到一个深色水杯' }, a);
  console.log((r4.code === 200 ? '✓' : '✗') + ' 管理员改任意信息允许: ' + r4.msg);

  // 普通用户访问管理端接口
  const r5 = await call('GET', '/admin/users', null, u);
  console.log((r5.code === 403 ? '✓' : '✗') + ' 普通用户访问管理接口被拒: ' + r5.msg);

  // 用户类型是否正确返回
  const me = (await call('GET', '/auth/me', null, u)).data;
  console.log((me.userType === 1 ? '✓' : '✗') + ' 失主 userType=' + me.userType + '，角色=' + me.role);
})();
