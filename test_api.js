'use strict';
/** 引路人 Java 版接口自测 */
const BASE = 'http://127.0.0.1:8080/api';
let pass = 0, fail = 0;
const ok = (c, m) => { if (c) { pass++; console.log('  ✓ ' + m); } else { fail++; console.log('  ✗ ' + m); } };

async function call(method, path, body, token) {
  const res = await fetch(BASE + path, {
    method,
    headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: 'Bearer ' + token } : {}) },
    body: body ? JSON.stringify(body) : undefined,
  });
  return res.json();
}

(async () => {
  console.log('\n[1] 健康检查');
  const h = await call('GET', '/health');
  ok(h.code === 200 && h.data.status === 'up', '服务在线 - ' + h.data.runtime);

  console.log('\n[2] 登录');
  const l1 = await call('POST', '/auth/login', { username: 'demo_loser', password: '123456' });
  ok(l1.code === 200 && l1.data.token, '失主登录成功');
  const l2 = await call('POST', '/auth/login', { username: 'demo_finder', password: '123456' });
  ok(l2.code === 200, '拾获者登录成功');
  const la = await call('POST', '/auth/login', { username: 'admin', password: '123456' });
  ok(la.code === 200 && la.data.user.role === 'admin', '管理员登录成功');
  const bad = await call('POST', '/auth/login', { username: 'demo_loser', password: 'x' });
  ok(bad.code !== 200, '错误密码被拒绝');

  console.log('\n[3] 列表与搜索');
  const list = await call('GET', '/posts', null, l1.data.token);
  ok(list.code === 200 && list.data.length >= 12, '列表返回 ' + list.data.length + ' 条');
  ok(list.data[0].ownerName, '带出发布人昵称：' + list.data[0].ownerName);
  const byType = await call('GET', '/posts?type=2', null, l1.data.token);
  ok(byType.data.every(p => p.type === 2), '按类型筛选正确');
  const kw = await call('GET', '/posts?keyword=' + encodeURIComponent('雨伞'), null, l1.data.token);
  ok(kw.data.length > 0, '关键词搜索命中 ' + kw.data.length + ' 条');

  console.log('\n[4] 发布并匹配');
  const created = await call('POST', '/posts', {
    type: 1,
    description: '深蓝色不锈钢保温杯，杯身有一张白色贴纸，在图书馆四楼自习区丢的',
    lostPlace: '图书馆四楼',
    lostTime: '2026-11-20 15:00:00',
    secretQ: '杯盖内侧写了什么字',
    secretA: 'ZBY',
  }, l1.data.token);
  ok(created.code === 200, '发布成功');
  const post = created.data.post;
  const ms = created.data.matches || [];
  ok(ms.length > 0, '返回 ' + ms.length + ' 条匹配');
  ok(ms[0] && /水杯|保温杯/.test(ms[0].candidateTitle), 'Top1 是水杯类：' + (ms[0] && ms[0].candidateTitle));
  ok(ms[0] && Math.round(ms[0].score * 100) >= 50, 'Top1 相似度 ' + Math.round(ms[0].score * 100) + '%');
  ok(ms[0] && ms[0].reason && ms[0].reason.length > 4, '匹配理由：' + (ms[0] && ms[0].reason));
  ok(created.data.extracted.category === '生活', '自动识别分类：' + created.data.extracted.category);

  console.log('\n[5] 详情');
  const d = await call('GET', '/posts/' + post.id, null, l1.data.token);
  ok(d.code === 200 && d.data.matches.length > 0, '详情返回匹配列表');
  ok(d.data.contactUnlocked === true, '本人可见（owner）');

  console.log('\n[6] 认领核验');
  const wrong = await call('POST', `/posts/${post.id}/claim`, { answer: '错误' }, l2.data.token);
  ok(wrong.code === 200 && wrong.data.passed === false && wrong.data.left === 2, '答错返回剩余 2 次');
  const right = await call('POST', `/posts/${post.id}/claim`, { answer: 'ZBY' }, l2.data.token);
  ok(right.code === 200 && right.data.passed === true, '答对核验通过');
  ok(right.data.contact && right.data.contact.includes('张同学'), '解锁联系方式：' + right.data.contact);

  console.log('\n[7] 我的 / 通知 / 看板');
  const myPosts = await call('GET', '/my/posts', null, l1.data.token);
  ok(myPosts.code === 200 && myPosts.data.length > 0, '我的发布 ' + myPosts.data.length + ' 条');
  const myClaims = await call('GET', '/my/claims', null, l2.data.token);
  ok(myClaims.code === 200 && myClaims.data.length > 0, '我的认领 ' + myClaims.data.length + ' 条');
  const notes = await call('GET', '/notices', null, l1.data.token);
  ok(notes.code === 200 && notes.data.length > 0, '通知 ' + notes.data.length + ' 条');
  const dash = await call('GET', '/dashboard', null, la.data.token);
  ok(dash.code === 200 && dash.data.total >= 13, '看板 total=' + dash.data.total + '，认领通过率 ' + dash.data.claimRate + '%');

  console.log('\n[8] 归还闭环');
  const cid = myClaims.data[0].id;
  const ret = await call('POST', `/claims/${cid}/return`, null, l2.data.token);
  ok(ret.code === 200, '确认归还成功');

  console.log('\n[9] 权限');
  const forbidden = await call('GET', '/admin/users', null, l1.data.token);
  ok(forbidden.code === 403, '普通用户访问管理端被拒');
  const users = await call('GET', '/admin/users', null, la.data.token);
  ok(users.code === 200 && users.data.length >= 3, '管理员可查用户列表');

  console.log(`\n结果：${pass} 通过，${fail} 失败\n`);
  process.exit(fail ? 1 : 0);
})();
