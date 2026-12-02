/* 引路人 · 前端逻辑（Vue 3 + Element Plus，无构建） */
const { createApp } = Vue;
const { ElMessage, ElMessageBox } = ElementPlus;

const app = createApp({
  data() {
    return {
      token: localStorage.getItem('yl_token') || '',
      user: null,
      page: 'dashboard',
      loading: false,
      saving: false,
      loginForm: { username: '', password: '' },
      authTab: 'login',
      regForm: { userType: 1, username: '', nickname: '', studentNo: '', password: '', password2: '' },
      profileVisible: false,
      profileForm: { username: '', nickname: '', studentNo: '' },
      pwdForm: { oldPassword: '', newPassword: '' },

      posts: [], query: { keyword: '', type: null, category: null },
      pageNo: 1, pageSize: 10,
      categories: ['证件', '电子', '生活', '书籍', '其他'],

      claims: [], notices: [], users: [], dash: {}, myPosts: [],
      formVisible: false, form: {},
      detailVisible: false, detail: { post: null, matches: [] },
      claimAnswer: '',
    };
  },

  computed: {
    pageTitle() {
      return { dashboard: '数据看板', post: '失物招领', claim: '我的认领', notice: '消息通知', user: '用户管理' }[this.page];
    },
    pagedPosts() {
      const s = (this.pageNo - 1) * this.pageSize;
      return this.posts.slice(s, s + this.pageSize);
    },
    maxPlace() {
      const v = Object.values(this.dash.byPlace || {});
      return v.length ? Math.max(...v) : 1;
    },
    isAdmin() { return this.user && this.user.role === 'admin'; },
    roleName() {
      if (!this.user) return '';
      return this.user.role === 'admin' ? '管理员' : '用户';
    },
    menus() {
      if (this.isAdmin) {
        return [
          { key: 'dashboard', label: '数据看板' },
          { key: 'post', label: '全部信息管理' },
          { key: 'user', label: '用户管理' },
          { key: 'notice', label: '消息通知' },
        ];
      }
      return [
        { key: 'post', label: '失物招领' },
        { key: 'my', label: '我的发布' },
        { key: 'claim', label: '我的认领' },
        { key: 'notice', label: '消息通知' },
        { key: 'profile', label: '个人中心' },
      ];
    },
    stats() {
      const d = this.dash;
      return [
        { label: '信息总数', value: d.total || 0, color: 'c1' },
        { label: '已匹配线索', value: d.matched || 0, color: 'c2' },
        { label: '成功归还', value: d.done || 0, color: 'c3' },
        { label: '认领通过率', value: (d.claimRate || 0) + '%', color: 'c4' },
      ];
    },
  },

  methods: {
    async req(path, opts = {}) {
      const headers = { 'Content-Type': 'application/json', ...(opts.headers || {}) };
      if (this.token) headers.Authorization = 'Bearer ' + this.token;
      const res = await fetch('/api' + path, { ...opts, headers });
      const j = await res.json();
      if (j.code !== 200) {
        if (j.code === 401) { this.logout(true); }
        throw new Error(j.msg || '请求失败');
      }
      return j.data;
    },

    // ---------------- 登录
    async doLogin() {
      if (!this.loginForm.username || !this.loginForm.password) return ElMessage.warning('请输入账号和密码');
      this.loading = true;
      try {
        const d = await this.req('/auth/login', { method: 'POST', body: JSON.stringify(this.loginForm) });
        this.token = d.token;
        this.user = d.user;
        localStorage.setItem('yl_token', d.token);
        this.loginForm.password = '';
        ElMessage.success('欢迎回来，' + d.user.nickname + '（' + (d.user.role === 'admin' ? '管理员' : (d.user.userType === 2 ? '拾获者' : '失主')) + '）');
        this.go(d.user.role === 'admin' ? 'dashboard' : 'post');
      } catch (e) {
        ElMessage.error(e.message);
      } finally {
        this.loading = false;
      }
    },

    async doRegister() {
      const f = this.regForm;
      if (!f.username || !f.nickname || !f.password) return ElMessage.warning('请填写完整信息');
      if (f.password !== f.password2) return ElMessage.warning('两次输入的密码不一致');
      if (f.password.length < 6) return ElMessage.warning('密码至少 6 位');
      this.loading = true;
      try {
        const d = await this.req('/auth/register', { method: 'POST', body: JSON.stringify({ ...f, userType: 1 }) });
        this.token = d.token;
        this.user = d.user;
        localStorage.setItem('yl_token', d.token);
        ElMessage.success('注册成功，已自动登录');
        this.go('post');
      } catch (e) {
        ElMessage.error(e.message);
      } finally {
        this.loading = false;
      }
    },

    openProfile() {
      this.profileForm = {
        username: this.user.username,
        nickname: this.user.nickname,
        studentNo: this.user.studentNo || '',
      };
      this.pwdForm = { oldPassword: '', newPassword: '' };
      this.profileVisible = true;
    },

    async saveProfile() {
      this.saving = true;
      try {
        const u = await this.req('/auth/profile', { method: 'PUT', body: JSON.stringify(this.profileForm) });
        if (this.pwdForm.oldPassword || this.pwdForm.newPassword) {
          if (!this.pwdForm.oldPassword || !this.pwdForm.newPassword) {
            throw new Error('修改密码需同时填写原密码与新密码');
          }
          await this.req('/auth/password', { method: 'PUT', body: JSON.stringify(this.pwdForm) });
        }
        this.user = u;
        ElMessage.success('资料已更新');
        this.profileVisible = false;
      } catch (e) {
        ElMessage.error(e.message);
      } finally {
        this.saving = false;
      }
    },

    logout(silent) {
      this.token = ''; this.user = null;
      localStorage.removeItem('yl_token');
      if (!silent) ElMessage.success('已退出');
    },

    onCommand(cmd) {
      if (cmd === 'logout') this.logout();
      if (cmd === 'profile') this.openProfile();
    },

    go(page) {
      this.page = page;
      if (page === 'dashboard') this.loadDashboard();
      if (page === 'post') this.loadPosts();
      if (page === 'my') this.loadMyPosts();
      if (page === 'profile') this.loadProfilePage();
      if (page === 'claim') this.loadClaims();
      if (page === 'notice') this.loadNotices();
      if (page === 'user') this.loadUsers();
    },

    // ---------------- 看板
    async loadDashboard() { this.dash = await this.req('/dashboard'); },

    // ---------------- 信息
    async loadPosts() {
      this.loading = true;
      try {
        const p = new URLSearchParams();
        if (this.query.type) p.set('type', this.query.type);
        if (this.query.category) p.set('category', this.query.category);
        if (this.query.keyword) p.set('keyword', this.query.keyword);
        if (this.isAdmin && this.query.status !== undefined && this.query.status !== null && this.query.status !== '') {
          p.set('status', this.query.status);
        }
        this.posts = await this.req((this.isAdmin ? '/admin/posts?' : '/posts?') + p.toString());
        this.pageNo = 1;
      } finally { this.loading = false; }
    },
    resetQuery() { this.query = { keyword: '', type: null, category: null }; this.loadPosts(); },

    openForm(row) {
      const defType = (this.user && this.user.userType === 2) ? 2 : 1;
      this.form = row ? { ...row } : { type: defType, category: '', lostPlace: '', title: '', description: '' };
      this.formVisible = true;
    },

    async savePost() {
      if (!this.form.description && !this.form.title) return ElMessage.warning('请填写标题或描述');
      this.saving = true;
      try {
        const body = { ...this.form };
        let created = null;
        if (this.form.id) {
          await this.req('/posts/' + this.form.id, { method: 'PUT', body: JSON.stringify(body) });
          ElMessage.success('已保存');
        } else {
          const r = await this.req('/posts', { method: 'POST', body: JSON.stringify(body) });
          created = r.post;
          const n = (r.matches || []).length;
          if (n > 0) {
            ElMessage({ message: '发布成功，已匹配到 ' + n + ' 条线索', type: 'success', duration: 2500 });
          } else {
            ElMessage({ message: '发布成功，暂时没有匹配到线索', type: 'warning', duration: 3000 });
          }
        }
        this.formVisible = false;
        await this.loadPosts();
        if (created) {
          setTimeout(() => this.openDetail(created), 400);
        }
      } catch (e) { ElMessage.error(e.message); }
      finally { this.saving = false; }
    },

    async removePost(row) {
      try {
        await ElMessageBox.confirm('确定删除「' + row.title + '」吗？', '提示', { type: 'warning' });
      } catch { return; }
      await this.req('/posts/' + row.id, { method: 'DELETE' });
      ElMessage.success('已删除');
      this.loadPosts();
    },

    async openDetail(row) {
      const d = await this.req('/posts/' + row.id);
      this.detail = d;
      this.claimAnswer = '';
      this.detailVisible = true;
    },

    async doClaim() {
      if (!this.claimAnswer || !this.claimAnswer.trim()) return ElMessage.warning('请填写答案');
      try {
        const r = await this.req('/posts/' + this.detail.post.id + '/claim',
          { method: 'POST', body: JSON.stringify({ answer: this.claimAnswer }) });
        ElMessage.success('答案已提交给 ' + (r.ownerName || '发布者') + '，等待对方确认');
        this.claimAnswer = '';
        this.openDetail(this.detail.post);
      } catch (e) { ElMessage.error(e.message); }
    },

    async judgeClaim(c, pass) {
      try {
        await ElMessageBox.confirm(
          pass ? '确认这条回答来自真正的失主？确认后将解锁联系方式。' : '确定驳回这条认领申请吗？',
          '认领判定', { type: 'warning' });
      } catch { return; }
      try {
        await this.req('/claims/' + c.id + '/judge', { method: 'POST', body: JSON.stringify({ pass }) });
        ElMessage.success(pass ? '已确认' : '已驳回');
        this.openDetail(this.detail.post);
      } catch (e) { ElMessage.error(e.message); }
    },

    // ---------------- 权限
    rowIndex(i) { return (this.pageNo - 1) * this.pageSize + i + 1; },

    canEdit(row) { return this.isAdmin || (this.user && row.userId === this.user.id); },

    async takedown(row) {
      try {
        await ElMessageBox.confirm('确定下架「' + row.title + '」吗？下架后用户端不可见', '提示', { type: 'warning' });
      } catch { return; }
      await this.req('/admin/posts/' + row.id + '/takedown', { method: 'POST' });
      ElMessage.success('已下架');
      this.loadPosts();
    },

    async batchTakedown() {
      const list = this.posts.filter(p => p.status === 4);
      if (!list.length) return ElMessage.info('没有已关闭的信息');
      try {
        await ElMessageBox.confirm('确定删除全部 ' + list.length + ' 条已关闭信息吗？', '提示', { type: 'warning' });
      } catch { return; }
      for (const p of list) await this.req('/posts/' + p.id, { method: 'DELETE' });
      ElMessage.success('已清理 ' + list.length + ' 条');
      this.loadPosts();
    },

    async loadMyPosts() { this.myPosts = await this.req('/my/posts'); },

    loadProfilePage() {
      this.profileForm = {
        username: this.user.username,
        nickname: this.user.nickname,
        studentNo: this.user.studentNo || '',
      };
      this.pwdForm = { oldPassword: '', newPassword: '' };
    },

    async doVerify(row) {
      try {
        await ElMessageBox.confirm(
          '确认「' + row.title + '」已经找到 / 已经归还了吗？核销后状态变为已完成。',
          '核销确认', { type: 'warning', confirmButtonText: '确认核销' });
      } catch { return; }
      try {
        await this.req('/posts/' + row.id + '/verify', { method: 'POST' });
        ElMessage.success('已核销');
        if (this.page === 'my') this.loadMyPosts();
        if (this.detailVisible && this.detail.post && this.detail.post.id === row.id) this.openDetail(row);
        if (this.page === 'post') this.loadPosts();
      } catch (e) { ElMessage.error(e.message); }
    },

    // ---------------- 认领
    async loadClaims() { this.claims = await this.req('/my/claims'); },
    async returnItem(row) {
      await this.req('/claims/' + row.id + '/return', { method: 'POST' });
      ElMessage.success('已确认归还');
      this.loadClaims();
    },

    // ---------------- 通知
    async loadNotices() { this.notices = await this.req('/notices'); },

    // ---------------- 用户
    async loadUsers() { this.users = await this.req('/admin/users'); },
    async toggleUser(row, enable) {
      const status = enable ? 0 : 1;
      await this.req('/admin/users/' + row.id + '/status', { method: 'POST', body: JSON.stringify({ status }) });
      row.status = status;
      ElMessage.success(enable ? '已启用' : '已停用');
    },

    // ---------------- 展示
    statusText(s) { return ['待匹配', '已匹配', '待认领', '已完成', '已关闭'][s] || '未知'; },
    statusType(s) { return ['info', 'warning', 'warning', 'success', 'danger'][s] || 'info'; },
    claimText(s) { return ['待对方确认', '已通过', '未通过', '已完成'][s] || '未知'; },
    claimTag(s) { return ['warning', 'success', 'danger', 'primary'][s] || 'info'; },
  },

  async mounted() {
    // 支持 ?token=xxx 直接进入（方便演示与截图）
    const qs = new URLSearchParams(location.search);
    if (qs.get('token')) {
      this.token = qs.get('token');
      localStorage.setItem('yl_token', this.token);
      history.replaceState(null, '', '/');
    }
    if (this.token) {
      try {
        this.user = await this.req('/auth/me');
        const want = qs.get('page');
        this.go(want || (this.user.role === 'admin' ? 'dashboard' : 'post'));
      } catch { this.logout(true); }
    }
  },
});

for (const [key, comp] of Object.entries(ElementPlusIconsVue)) app.component(key, comp);
app.use(ElementPlus);
app.mount('#app');
