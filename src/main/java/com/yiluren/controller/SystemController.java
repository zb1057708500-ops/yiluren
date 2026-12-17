package com.yiluren.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.yiluren.common.BizException;
import com.yiluren.common.Result;
import com.yiluren.entity.SysNotice;
import com.yiluren.entity.SysUser;
import com.yiluren.mapper.SysUserMapper;
import com.yiluren.service.PostService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class SystemController {

    private final PostService postService;
    private final SysUserMapper userMapper;

    @GetMapping("/notices")
    public Result<List<SysNotice>> notices(@RequestAttribute("uid") Long uid) {
        return Result.ok(postService.notices(uid));
    }

    @GetMapping("/dashboard")
    public Result<Map<String, Object>> dashboard() {
        return Result.ok(postService.dashboard());
    }

    /** 管理端：用户列表 */
    @GetMapping("/admin/users")
    public Result<List<SysUser>> users() {
        List<SysUser> list = userMapper.selectList(new LambdaQueryWrapper<SysUser>().orderByAsc(SysUser::getId));
        return Result.ok(list);
    }

    /** 管理端：启用/停用账号 */
    @PostMapping("/admin/users/{id}/status")
    public Result<Void> setStatus(@PathVariable Long id, @RequestBody Map<String, Integer> body,
                                  @RequestAttribute(value = "user", required = false) SysUser me) {
        SysUser u = userMapper.selectById(id);
        if (u == null) throw new BizException("用户不存在");
        int status = body.getOrDefault("status", 0);

        // 不能停用当前登录的账号，否则会把自己锁死
        if (status != 0 && me != null && id.equals(me.getId())) {
            throw new BizException("不能停用当前登录账号");
        }
        // 不能停用最后一个管理员
        if (status != 0 && "admin".equals(u.getRole())) {
            long otherAdmins = userMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                    .eq(SysUser::getRole, "admin")
                    .eq(SysUser::getStatus, 0)
                    .ne(SysUser::getId, id));
            if (otherAdmins == 0) {
                throw new BizException("不能停用最后一个管理员");
            }
        }

        u.setStatus(status);
        userMapper.updateById(u);
        return Result.ok();
    }

    /** 管理端：下架信息 */
    @PostMapping("/admin/posts/{id}/takedown")
    public Result<Void> takedown(@PathVariable Long id) {
        postService.takedown(id);
        return Result.ok();
    }

    @GetMapping("/health")
    public Result<Map<String, Object>> health() {
        return Result.ok(Map.of("status", "up", "runtime", "Spring Boot 3.2 / MySQL 8.0"));
    }
}
