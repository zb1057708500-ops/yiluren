package com.yiluren.controller;

import com.yiluren.common.BizException;
import com.yiluren.common.Result;
import com.yiluren.entity.BizClaim;
import com.yiluren.entity.BizMatch;
import com.yiluren.entity.BizPost;
import com.yiluren.entity.SysUser;
import com.yiluren.mapper.BizPostMapper;
import com.yiluren.service.PostService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class PostController {

    private final PostService postService;
    private final BizPostMapper postMapper;

    @GetMapping("/posts")
    public Result<List<BizPost>> list(@RequestParam(required = false) Integer type,
                                      @RequestParam(required = false) String category,
                                      @RequestParam(required = false) String keyword,
                                      @RequestParam(required = false) String status) {
        return Result.ok(postService.list(type, category, keyword, status));
    }

    @GetMapping("/posts/{id}")
    public Result<Map<String, Object>> detail(@PathVariable Long id,
                                              @RequestAttribute(value = "user", required = false) SysUser me) {
        BizPost p = postService.detail(id);
        List<BizMatch> ms = postService.matches(id);
        Map<String, Object> m = new HashMap<>();
        m.put("post", p);
        m.put("matches", ms);

        boolean isOwner = me != null && me.getId().equals(p.getUserId());
        boolean isAdmin = me != null && "admin".equals(me.getRole());
        boolean approved = false;
        if (me != null && !isOwner) {
            approved = postService.hasApprovedClaim(id, me.getId());
        }
        m.put("isOwner", isOwner);
        m.put("contactUnlocked", isOwner || isAdmin || approved);
        if (isOwner || isAdmin || approved) {
            m.put("contact", postService.contactOf(p.getUserId()));
        }
        // 发布者：待他确认的认领申请
        if (isOwner) {
            m.put("claims", postService.claimsOfPost(id, me.getId()));
        }
        // 认领人：自己提交过的答案
        if (me != null && !isOwner) {
            m.put("myClaim", postService.myClaimOf(id, me.getId()));
        }
        return Result.ok(m);
    }

    @PostMapping("/posts")
    public Result<Map<String, Object>> create(@RequestBody BizPost form,
                                              @RequestAttribute("uid") Long uid) {
        return Result.ok(postService.publish(form, uid));
    }

    @PutMapping("/posts/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody BizPost form,
                               @RequestAttribute("user") SysUser me) {
        BizPost p = postMapper.selectById(id);
        if (p == null) throw new BizException("信息不存在");
        if (!"admin".equals(me.getRole()) && !p.getUserId().equals(me.getId())) throw new BizException(403, "只能修改自己的信息");
        form.setId(id);
        postMapper.updateById(form);
        return Result.ok();
    }

    @DeleteMapping("/posts/{id}")
    public Result<Void> delete(@PathVariable Long id, @RequestAttribute("user") SysUser me) {
        BizPost p = postMapper.selectById(id);
        if (p == null) throw new BizException("信息不存在");
        if (!"admin".equals(me.getRole()) && !p.getUserId().equals(me.getId())) throw new BizException(403, "只能删除自己的信息");
        postMapper.deleteById(id);
        return Result.ok();
    }

    @PostMapping("/matches/{id}/action")
    public Result<Void> matchAction(@PathVariable Long id, @RequestBody Map<String, Integer> body) {
        postService.matchAction(id, body.getOrDefault("action", 0));
        return Result.ok();
    }

    @GetMapping("/my/posts")
    public Result<List<BizPost>> myPosts(@RequestAttribute("uid") Long uid) {
        return Result.ok(postService.myPosts(uid));
    }

    /** 核销：发布者确认物品已找到 / 已归还 */
    @PostMapping("/posts/{id}/verify")
    public Result<BizPost> verify(@PathVariable Long id, @RequestAttribute("user") SysUser me) {
        return Result.ok(postService.verify(id, me));
    }

    /** 管理端：全部信息（含已核销、已下架） */
    @GetMapping("/admin/posts")
    public Result<List<BizPost>> adminList(@RequestParam(required = false) String status,
                                           @RequestParam(required = false) String keyword,
                                           @RequestAttribute("user") SysUser me) {
        if (!"admin".equals(me.getRole())) return Result.fail(403, "没有权限");
        return Result.ok(postService.adminList(status, keyword));
    }
}
