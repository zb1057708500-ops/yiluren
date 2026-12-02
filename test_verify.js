'use strict';
/** 核销流程自测 */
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
  const loser = (await call('POST', '/auth/login', { username: 'demo_loser', password: '123456' })).data;
  const finder = (await call('POST', '/auth/login', { username: 'demo_finder', password: '123456' })).data;
  const admin = (await call('POST', '/auth/login', { username: 'admin', password: '123456' })).data;

  console.log('\n[1] 用户身份统一');
  ok(loser.user.role === 'user', 'demo_loser 角色为 user（不再区分失主/拾获者）');
  ok(finder.user.role === 'user', 'demo_finder 同样是 user');

  console.log('\n[2] 发布者核销自己的信息');
  const mine = await call('GET', '/my/posts', null, loser.token);
  const target = mine.data.find(p => p.status !== 3) || mine.data[0];
  const v1 = await call('POST', `/posts/${target.id}/verify`, null, loser.token);
  ok(v1.code === 200 && v1.data.status === 3, '核销成功，状态=3');
  ok(!!v1.data.verifyTime, '记录核销时间：' + v1.data.verifyTime);

  console.log('\n[3] 重复核销与越权');
  const v2 = await call('POST', `/posts/${target.id}/verify`, null, loser.token);
  ok(v2.code !== 200 && v2.msg.includes('已经核销'), '重复核销被拒：' + v2.msg);
  const other = mine.data.find(p => p.id !== target.id);
  const v3 = await call('POST', `/posts/${other.id}/verify`, null, finder.token);
  ok(v3.code === 403, '非发布者核销被拒：' + v3.msg);

  console.log('\n[4] 管理员可看全部（含核销）');
  const all = await call('GET', '/admin/posts', null, admin.token);
  ok(all.code === 200 && all.data.length >= 12, '管理端返回 ' + all.data.length + ' 条（含已核销）');
  const v = all.data.find(p => p.verifyTime);
  ok(!!v, '列表带核销时间：' + (v && v.title) + ' → ' + (v && v.verifyTime));
  const byStatus = await call('GET', '/admin/posts?status=3', null, admin.token);
  ok(byStatus.code === 200 && byStatus.data.every(p => p.status === 3), '按“已完成”筛选生效，共 ' + byStatus.data.length + ' 条');

  console.log('\n[5] 用户端看不到已下架');
  const takedown = await call('POST', `/admin/posts/${other.id}/takedown`, null, admin.token);
  ok(takedown.code === 200, '管理员下架一条信息');
  const userList = await call('GET', '/posts', null, loser.token);
  ok(!userList.data.some(p => p.id === other.id), '用户端列表已隐藏下架信息');
  const adminList = await call('GET', '/admin/posts', null, admin.token);
  ok(adminList.data.some(p => p.id === other.id), '管理端仍可见');

  console.log('\n[6] 核销后仍可查看详情');
  const d = await call('GET', '/posts/' + target.id, null, loser.token);
  ok(d.code === 200 && d.data.post.status === 3, '已核销信息详情可正常访问');

  console.log(`\n结果：${pass} 通过，${fail} 失败\n`);
  process.exit(fail ? 1 : 0);
})();
