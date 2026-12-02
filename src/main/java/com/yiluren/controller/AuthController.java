package com.yiluren.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.yiluren.common.BizException;
import com.yiluren.common.Result;
import com.yiluren.entity.SysUser;
import com.yiluren.mapper.SysUserMapper;
import com.yiluren.util.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final SysUserMapper userMapper;

    private static final Pattern USERNAME = Pattern.compile("^[A-Za-z0-9_]{3,20}$");
    private static final Pattern NICKNAME = Pattern.compile("^[\\u4e00-\\u9fa5A-Za-z0-9_]{2,12}$");

    // ---------------------------------------------------------------- 登录
    @PostMapping("/login")
    public Result<Map<String, Object>> login(@RequestBody Map<String, String> body) {
        String username = trim(body.get("username"));
        String password = body.get("password");
        if (username.isEmpty() || password == null || password.isEmpty()) {
            throw new BizException("请输入账号和密码");
        }
        SysUser u = userMapper.selectOne(new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, username));
        if (u == null) throw new BizException("账号或密码错误");
        if (u.getStatus() != 0) throw new BizException("账号已停用，请联系管理员");
        if (!SecurityUtils.hashPassword(u.getSalt(), password).equals(u.getPassword())) {
            throw new BizException("账号或密码错误");
        }
        Map<String, Object> m = new HashMap<>();
        m.put("token", SecurityUtils.sign(u.getId()));
        m.put("user", u);
        return Result.ok(m);
    }

    // ---------------------------------------------------------------- 注册
    @PostMapping("/register")
    public Result<Map<String, Object>> register(@RequestBody Map<String, Object> body) {
        String username = trim((String) body.get("username"));
        String nickname = trim((String) body.get("nickname"));
        String password = (String) body.get("password");
        String password2 = (String) body.get("password2");
        String studentNo = trim((String) body.get("studentNo"));
        int userType = body.get("userType") == null ? 1 : Integer.parseInt(String.valueOf(body.get("userType")));

        if (!USERNAME.matcher(username).matches()) {
            throw new BizException("账号需为 3–20 位字母、数字或下划线");
        }
        if (!NICKNAME.matcher(nickname).matches()) {
            throw new BizException("昵称需为 2–12 位汉字、字母或数字");
        }
        if (password == null || password.length() < 6) {
            throw new BizException("密码至少 6 位");
        }
        if (!password.equals(password2)) {
            throw new BizException("两次输入的密码不一致");
        }
        if (userType != 1 && userType != 2) {
            throw new BizException("只能注册为失主或拾获者");
        }
        if (userMapper.selectCount(new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, username)) > 0) {
            throw new BizException("该账号已被注册，请换一个");
        }

        SysUser u = new SysUser();
        u.setUsername(username);
        u.setNickname(nickname);
        u.setSalt(SecurityUtils.randomSalt());
        u.setPassword(SecurityUtils.hashPassword(u.getSalt(), password));
        u.setRole("user");
        u.setUserType(userType);
        u.setStudentNo(studentNo.isEmpty() ? null : studentNo);
        u.setStatus(0);
        userMapper.insert(u);

        Map<String, Object> m = new HashMap<>();
        m.put("token", SecurityUtils.sign(u.getId()));
        m.put("user", u);
        return Result.ok(m);
    }

    // ---------------------------------------------------------------- 当前用户
    @GetMapping("/me")
    public Result<SysUser> me(@RequestAttribute("user") SysUser user) {
        return Result.ok(user);
    }

    // ---------------------------------------------------------------- 修改自己的账号 / 昵称
    @PutMapping("/profile")
    public Result<SysUser> updateProfile(@RequestBody Map<String, String> body,
                                         @RequestAttribute("user") SysUser me) {
        String nickname = trim(body.get("nickname"));
        String username = trim(body.get("username"));
        String studentNo = trim(body.get("studentNo"));

        SysUser u = userMapper.selectById(me.getId());
        if (u == null) throw new BizException("用户不存在");
        if (u.getStatus() != 0) throw new BizException("账号已停用");

        if (!nickname.isEmpty()) {
            if (!NICKNAME.matcher(nickname).matches()) throw new BizException("昵称需为 2–12 位汉字、字母或数字");
            u.setNickname(nickname);
        }
        if (!username.isEmpty() && !username.equals(u.getUsername())) {
            if (!USERNAME.matcher(username).matches()) throw new BizException("账号需为 3–20 位字母、数字或下划线");
            Long dup = userMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                    .eq(SysUser::getUsername, username).ne(SysUser::getId, u.getId()));
            if (dup > 0) throw new BizException("该账号已被占用");
            u.setUsername(username);
        }
        if (body.containsKey("studentNo")) {
            u.setStudentNo(studentNo.isEmpty() ? null : studentNo);
        }
        userMapper.updateById(u);
        return Result.ok(u);
    }

    // ---------------------------------------------------------------- 改密码
    @PutMapping("/password")
    public Result<Void> changePassword(@RequestBody Map<String, String> body,
                                       @RequestAttribute("user") SysUser me) {
        String oldPwd = body.get("oldPassword");
        String newPwd = body.get("newPassword");
        if (oldPwd == null || newPwd == null) throw new BizException("请填写原密码与新密码");
        if (newPwd.length() < 6) throw new BizException("新密码至少 6 位");
        SysUser u = userMapper.selectById(me.getId());
        if (!SecurityUtils.hashPassword(u.getSalt(), oldPwd).equals(u.getPassword())) {
            throw new BizException("原密码不正确");
        }
        u.setPassword(SecurityUtils.hashPassword(u.getSalt(), newPwd));
        userMapper.updateById(u);
        return Result.ok();
    }

    @PostMapping("/logout")
    public Result<Void> logout() {
        return Result.ok();
    }

    private String trim(String s) {
        return s == null ? "" : s.trim();
    }
}
