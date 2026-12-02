'use strict';
/** 新认领流程：拾获者提问 → 失主作答 → 拾获者判定 */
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
  const finder = (await call('POST', '/auth/login', { username: 'demo_finder', password: '123456' })).data;
  const loser = (await call('POST', '/auth/login', { username: 'demo_loser', password: '123456' })).data;

  console.log('\n[1] 拾获者发布招领（设置问题，不设答案）');
  const created = await call('POST', '/posts', {
    type: 2,
    title: '三教捡到一副眼镜',
    description: '三教 401 捡到一副黑框眼镜，镜腿上有贴纸',
    lostPlace: '三教401',
    lostTime: '2026-12-01 10:00:00',
    secretQ: '镜腿内侧刻了什么字母',
  }, finder.token);
  ok(created.code === 200, '发布成功');
  const post = created.data.post;
  ok(post.secretQ === '镜腿内侧刻了什么字母', '问题已保存：' + post.secretQ);
  ok(!post.secretHash, '没有保存标准答案（符合新逻辑）');

  console.log('\n[2] 失主看到问题并作答');
  const d1 = await call('GET', '/posts/' + post.id, null, loser.token);
  ok(d1.code === 200 && d1.data.post.secretQ, '失主能看到问题');
  ok(d1.data.contactUnlocked === false, '作答前看不到联系方式');
  const submit = await call('POST', `/posts/${post.id}/claim`, { answer: '刻着 ZY 两个字母' }, loser.token);
  ok(submit.code === 200 && submit.data.submitted === true, '答案已提交');

  console.log('\n[3] 提交后等待确认');
  const d2 = await call('GET', '/posts/' + post.id, null, loser.token);
  ok(d2.data.myClaim && d2.data.myClaim.status === 0, '状态为待对方确认');
  ok(d2.data.contactUnlocked === false, '确认前仍看不到联系方式');

  console.log('\n[4] 拾获者看到申请并确认');
  const d3 = await call('GET', '/posts/' + post.id, null, finder.token);
  ok(d3.data.isOwner === true && d3.data.claims.length === 1, '拾获者看到 1 条认领申请');
  const claim = d3.data.claims[0];
  ok(claim.answer.includes('ZY'), '能看到失主的回答：' + claim.answer);
  ok(claim.claimantName && claim.claimantName.includes('张同学'), '能看到申请人：' + claim.claimantName);

  const judge = await call('POST', `/claims/${claim.id}/judge`, { pass: true }, finder.token);
  ok(judge.code === 200 && judge.data.status === 1, '确认通过');

  console.log('\n[5] 通过后解锁联系方式');
  const d4 = await call('GET', '/posts/' + post.id, null, loser.token);
  ok(d4.data.contactUnlocked === true, '失主现在能看到联系方式');
  ok(d4.data.contact && d4.data.contact.includes('李同学'), '联系方式：' + d4.data.contact);

  console.log('\n[6] 越权校验');
  const fake = await call('POST', '/posts', {
    type: 2, title: '测试招领X', description: '测试用招领信息内容', lostPlace: '测试楼', secretQ: '测试问题',
  }, finder.token);
  const otherClaim = await call('POST', `/posts/${fake.data.post.id}/claim`, { answer: '随便答' }, loser.token);
  const badJudge = await call('POST', `/claims/${otherClaim.data.claimId}/judge`, { pass: true }, loser.token);
  ok(badJudge.code === 403, '非发布者不能判定：' + badJudge.msg);

  console.log('\n[7] 失物无需认领');
  const lostPost = (await call('GET', '/posts?type=1', null, loser.token)).data[0];
  const wrongType = await call('POST', `/posts/${lostPost.id}/claim`, { answer: 'x' }, finder.token);
  ok(wrongType.code !== 200, '对失物发起认领被拒：' + wrongType.msg);

  console.log(`\n结果：${pass} 通过，${fail} 失败\n`);
  process.exit(fail ? 1 : 0);
})();
